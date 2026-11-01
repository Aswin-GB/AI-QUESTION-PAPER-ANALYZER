package com.paperiq.service;

import com.paperiq.domain.BloomLevel;
import com.paperiq.domain.Difficulty;
import com.paperiq.domain.Question;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RuleBasedQuestionClassifier implements QuestionClassifier {
    private static final Pattern MARKS = Pattern.compile("\\b(\\d+(?:\\.\\d+)?)\\s*(?:marks?|pts?)\\b|\\[(\\d+(?:\\.\\d+)?)\\]");
    private static final Pattern COMMAND = Pattern.compile("^(?:\\s*\\d+[.)]?\\s*)?(define|list|name|state|identify|what is|who is)\\b", Pattern.CASE_INSENSITIVE);
    private static final String[] CREATE = {"design", "develop", "construct", "propose", "formulate", "create", "build"};
    private static final String[] EVALUATE = {"evaluate", "justify", "assess", "critique", "recommend", "defend"};
    private static final String[] ANALYZE = {"analyze", "analyse", "compare", "contrast", "differentiate", "examine", "investigate"};
    private static final String[] APPLY = {"implement", "solve", "calculate", "demonstrate", "write", "apply", "use"};
    private static final String[] UNDERSTAND = {"explain", "describe", "summarize", "interpret", "discuss", "illustrate"};

    @Override
    public Question classify(String rawText, int questionNumber) {
        String text = rawText == null ? "" : rawText.trim();
        String normalized = text.toLowerCase(Locale.ROOT);
        Double marks = extractMarks(text);
        BloomLevel bloom = detectBloom(normalized);
        int score = switch (bloom) {
            case REMEMBER -> 1;
            case UNDERSTAND -> 2;
            case APPLY -> 4;
            case ANALYZE -> 6;
            case EVALUATE, CREATE -> 8;
        };
        if (marks != null) score += marks >= 10 ? 2 : marks >= 5 ? 1 : 0;
        long clauses = normalized.split("\\b(?:and|then|also|while|whereas|given)\\b").length;
        if (clauses >= 3) score++;
        if (text.length() > 220) score++;
        score = Math.min(10, score);
        Difficulty difficulty = score <= 2 ? Difficulty.EASY : score <= 5 ? Difficulty.MEDIUM : Difficulty.HARD;
        boolean ambiguous = text.length() < 18 || !endsLikeQuestion(text)
                || (bloom == BloomLevel.UNDERSTAND && !containsAny(text, UNDERSTAND));
        String explanation = "Estimated from the action verb (" + bloom.name().toLowerCase(Locale.ROOT)
                + "), prompt structure" + (marks == null ? "" : ", and " + marks + " marks")
                + ". Complexity score " + score + "/10; " + difficulty.name().toLowerCase(Locale.ROOT)
                + " reflects cognitive demand and expected reasoning.";
        return new Question(text, questionNumber, marks, bloom, difficulty, score, explanation, ambiguous);
    }

    @Override
    public List<Question> classifyAll(List<String> questions) {
        List<Question> results = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) results.add(classify(questions.get(i), i + 1));
        return results;
    }

    private BloomLevel detectBloom(String text) {
        if (containsAny(text, CREATE)) return BloomLevel.CREATE;
        if (containsAny(text, EVALUATE)) return BloomLevel.EVALUATE;
        if (containsAny(text, ANALYZE)) return BloomLevel.ANALYZE;
        if (containsAny(text, APPLY)) return BloomLevel.APPLY;
        if (containsAny(text, UNDERSTAND)) return BloomLevel.UNDERSTAND;
        Matcher command = COMMAND.matcher(text);
        return command.find() ? BloomLevel.REMEMBER : BloomLevel.UNDERSTAND;
    }
    private boolean containsAny(String text, String[] words) {
        for (String word : words) if (text.matches("(?s).*\\b" + Pattern.quote(word) + "\\b.*")) return true;
        return false;
    }
    private Double extractMarks(String text) {
        Matcher matcher = MARKS.matcher(text);
        if (!matcher.find()) return null;
        return Double.valueOf(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
    }
    private boolean endsLikeQuestion(String text) {
        return text.endsWith("?") || text.endsWith(".") || text.length() >= 30;
    }
}
