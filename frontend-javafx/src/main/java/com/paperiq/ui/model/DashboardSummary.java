package com.paperiq.ui.model;

import java.util.List;
import java.util.Map;

public record DashboardSummary(
        long totalPapers,
        long totalQuestions,
        long easy,
        long medium,
        long hard,
        Map<String, Long> bloomLevels,
        List<HistoryItem> recentAnalyses
) {
}
