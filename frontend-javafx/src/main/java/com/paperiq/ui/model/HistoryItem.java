package com.paperiq.ui.model;

import java.time.Instant;
import java.util.UUID;

public record HistoryItem(
        UUID id,
        String paperName,
        String subject,
        Instant analyzedAt,
        int totalQuestions,
        long easy,
        long medium,
        long hard
) {
}
