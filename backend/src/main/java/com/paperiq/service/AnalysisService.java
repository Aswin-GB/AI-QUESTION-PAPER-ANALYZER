package com.paperiq.service;

import com.paperiq.domain.*;
import com.paperiq.repository.PaperAnalysisRepository;
import com.paperiq.repository.QuestionRepository;
import com.paperiq.web.AnalysisDtos.*;
import com.paperiq.web.ApiException;
import com.paperiq.web.AnalysisException;
import com.paperiq.web.EmptyQuestionPaperException;
import com.paperiq.web.UnsupportedFileException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalysisService {
    private static final Logger log = LoggerFactory.getLogger(AnalysisService.class);
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Set<String> EXTENSIONS = Set.of(".pdf", ".docx", ".pptx", ".txt", ".png", ".jpg", ".jpeg");
    private final PaperAnalysisRepository analyses;
    private final QuestionRepository questions;
    private final DocumentTextExtractor extractor;
    private final QuestionTextParser parser;
    private final QuestionClassifier classifier;

    public AnalysisService(PaperAnalysisRepository analyses, QuestionRepository questions,
                           DocumentTextExtractor extractor, QuestionTextParser parser, QuestionClassifier classifier) {
        this.analyses = analyses; this.questions = questions; this.extractor = extractor;
        this.parser = parser; this.classifier = classifier;
    }

    public ExtractedQuestions extract(MultipartFile file) {
        validateFile(file);
        String text = extractor.extract(file);
        List<String> parsed = parser.split(text);
        if (parsed.isEmpty()) throw new EmptyQuestionPaperException("No questions could be identified. Try pasting the questions manually.");
        String original = file.getOriginalFilename() == null ? "Question paper" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        return new ExtractedQuestions(original, parsed);
    }

    @Transactional
    public AnalysisView create(CreateRequest request) {
        List<String> cleaned = request.questions().stream().map(String::trim).filter(s -> !s.isBlank()).limit(100).toList();
        if (cleaned.isEmpty()) throw new EmptyQuestionPaperException("Add at least one question before starting the analysis.");
        PaperAnalysis paper = new PaperAnalysis(request.paperName().trim(), request.subject());
        try {
            classifier.classifyAll(cleaned).forEach(paper::addQuestion);
        } catch (RuntimeException exception) {
            log.error("Question classification failed", exception);
            throw new AnalysisException("Question analysis could not be completed. Please review the question text and try again.", exception);
        }
        return view(analyses.save(paper));
    }

    @Transactional(readOnly = true)
    public AnalysisView get(UUID id) { return view(find(id)); }

    @Transactional(readOnly = true)
    public List<HistoryItem> history(String search) {
        List<PaperAnalysis> rows = search == null || search.isBlank()
                ? analyses.findAll().stream().sorted(Comparator.comparing(PaperAnalysis::getAnalyzedAt).reversed()).toList()
                : analyses.findByPaperNameContainingIgnoreCaseOrderByAnalyzedAtDesc(search.trim());
        return rows.stream().map(this::historyItem).toList();
    }

    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        List<PaperAnalysis> all = analyses.findAll();
        long easy = 0, medium = 0, hard = 0, total = 0;
        Map<BloomLevel, Long> bloomLevels = new EnumMap<>(BloomLevel.class);
        for (BloomLevel level : BloomLevel.values()) bloomLevels.put(level, 0L);
        for (PaperAnalysis a : all) for (Question q : a.getQuestions()) {
            total++;
            switch (q.getEffectiveDifficulty()) {
                case EASY -> easy++;
                case MEDIUM -> medium++;
                case HARD -> hard++;
            }
            bloomLevels.compute(q.getEffectiveBloomLevel(), (level, count) -> count + 1);
        }
        List<HistoryItem> recent = all.stream().sorted(Comparator.comparing(PaperAnalysis::getAnalyzedAt).reversed())
                .limit(6).map(this::historyItem).toList();
        return new Dashboard(all.size(), total, easy, medium, hard, bloomLevels, recent);
    }

    @Transactional(readOnly = true)
    public List<QuestionBankItem> questionBank() {
        return analyses.findAll().stream().flatMap(paper -> paper.getQuestions().stream()
                .map(q -> new QuestionBankItem(q.getId(), paper.getId(), paper.getPaperName(), q.getQuestionNumber(),
                        q.getText(), q.getEffectiveBloomLevel(), q.getEffectiveDifficulty(), q.getMarks(), q.getExplanation())))
                .toList();
    }

    @Transactional
    public AnalysisView review(UUID id, UUID questionId, ReviewRequest request) {
        Question question = questions.findById(questionId).orElseThrow(() -> new ApiException("Question not found."));
        if (request.difficulty() == null || request.bloomLevel() == null)
            throw new ApiException("Select both a difficulty and Bloom level.");
        PaperAnalysis paper = find(id);
        if (paper.getQuestions().stream().noneMatch(q -> q.getId().equals(questionId)))
            throw new ApiException("This question does not belong to the selected analysis.");
        question.review(request.bloomLevel(), request.difficulty());
        return view(paper);
    }

    @Transactional
    public void delete(UUID id) { analyses.delete(find(id)); }

    private PaperAnalysis find(UUID id) {
        return analyses.findById(id).orElseThrow(() -> new ApiException("Analysis not found."));
    }
    private AnalysisView view(PaperAnalysis paper) {
        List<QuestionView> questionViews = paper.getQuestions().stream().map(q -> new QuestionView(q.getId(),
                q.getQuestionNumber(), q.getText(), q.getMarks(), q.getEffectiveBloomLevel(), q.getEffectiveDifficulty(),
                q.getComplexityScore(), q.getExplanation(), q.isReviewRecommended(), q.getBloomLevel(), q.getDifficulty(),
                q.getReviewedBloomLevel(), q.getReviewedDifficulty())).toList();
        long easy = count(paper, Difficulty.EASY), medium = count(paper, Difficulty.MEDIUM), hard = count(paper, Difficulty.HARD);
        int total = questionViews.size();
        return new AnalysisView(paper.getId(), paper.getPaperName(), paper.getSubject(), paper.getAnalyzedAt(), total,
                easy, medium, hard, percent(easy, total), percent(medium, total), percent(hard, total), questionViews);
    }
    private HistoryItem historyItem(PaperAnalysis paper) {
        return new HistoryItem(paper.getId(), paper.getPaperName(), paper.getSubject(), paper.getAnalyzedAt(),
                paper.getQuestions().size(), count(paper, Difficulty.EASY), count(paper, Difficulty.MEDIUM), count(paper, Difficulty.HARD));
    }
    private long count(PaperAnalysis paper, Difficulty difficulty) {
        return paper.getQuestions().stream().filter(q -> q.getEffectiveDifficulty() == difficulty).count();
    }
    private double percent(long count, int total) { return total == 0 ? 0 : Math.round(count * 1000.0 / total) / 10.0; }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ApiException("Choose a non-empty question paper to upload.");
        if (file.getSize() > MAX_BYTES) throw new ApiException("The file is larger than the 10 MB limit.");
        String name = file.getOriginalFilename() == null ? "" : Paths.get(file.getOriginalFilename()).getFileName().toString().toLowerCase(Locale.ROOT);
        String extension = EXTENSIONS.stream().filter(name::endsWith).findFirst().orElseThrow(() ->
                new UnsupportedFileException("Unsupported format. Use PDF, PPTX, DOCX, TXT, PNG or JPG."));
        try {
            byte[] bytes = file.getBytes();
            boolean valid = switch (extension) {
                case ".pdf" -> startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII));
                case ".png" -> startsWith(bytes, new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
                case ".jpg", ".jpeg" -> bytes.length > 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
                case ".docx", ".pptx" -> startsWith(bytes, new byte[]{'P', 'K', 3, 4});
                case ".txt" -> validText(bytes);
                default -> false;
            };
            if (!valid) throw new UnsupportedFileException("The file content does not match its " + extension + " extension.");
        } catch (java.io.IOException ex) {
            throw new ApiException("The uploaded file could not be read.");
        }
    }
    private boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (bytes[i] != prefix[i]) return false;
        return true;
    }
    private boolean validText(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
            return text.indexOf('\0') < 0 && !text.isBlank()
                    && text.chars().filter(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t').count() < text.length() / 20;
        } catch (java.nio.charset.CharacterCodingException exception) {
            return false;
        }
    }
}
