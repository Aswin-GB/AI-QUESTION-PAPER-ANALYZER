package com.paperiq.web;

import com.paperiq.domain.BloomLevel;
import com.paperiq.domain.Difficulty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AnalysisDtos {
    private AnalysisDtos() {}
    public record CreateRequest(@NotBlank @Size(max = 180) String paperName,
                                @Size(max = 120) String subject,
                                @NotEmpty List<@NotBlank @Size(max = 4000) String> questions) {}
    public record ReviewRequest(BloomLevel bloomLevel, Difficulty difficulty) {}
    public record QuestionView(UUID id, int questionNumber, String text, Double marks, BloomLevel bloomLevel,
                               Difficulty difficulty, int complexityScore, String explanation, boolean reviewRecommended,
                               BloomLevel predictedBloomLevel, Difficulty predictedDifficulty,
                               BloomLevel reviewedBloomLevel, Difficulty reviewedDifficulty) {}
    public record AnalysisView(UUID id, String paperName, String subject, Instant analyzedAt, int totalQuestions,
                               long easy, long medium, long hard, double easyPercent, double mediumPercent,
                               double hardPercent, List<QuestionView> questions) {}
    public record HistoryItem(UUID id, String paperName, String subject, Instant analyzedAt, int totalQuestions,
                              long easy, long medium, long hard) {}
    public record Dashboard(long totalPapers, long totalQuestions, long easy, long medium, long hard,
                            java.util.Map<BloomLevel, Long> bloomLevels, List<HistoryItem> recentAnalyses) {}
    public record QuestionBankItem(UUID id, UUID analysisId, String paperName, int questionNumber, String text,
                                   BloomLevel bloomLevel, Difficulty difficulty, Double marks, String explanation) {}
    public record ExtractedQuestions(String paperName, List<String> questions) {}
}
