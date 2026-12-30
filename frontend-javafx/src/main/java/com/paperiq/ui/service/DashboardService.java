package com.paperiq.ui.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.paperiq.ui.model.DashboardSummary;
import com.paperiq.ui.model.HistoryItem;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DashboardService extends ApiService {
    public DashboardSummary fetchDashboard() throws IOException, InterruptedException {
        return fetchJson("/api/dashboard", json -> {
            Map<String, Long> bloomLevels = new HashMap<>();
            JsonNode bloomNode = json.get("bloomLevels");
            if (bloomNode != null && bloomNode.isObject()) {
                bloomNode.fields().forEachRemaining(entry -> bloomLevels.put(entry.getKey(), entry.getValue().asLong()));
            }

            List<HistoryItem> recent = new ArrayList<>();
            JsonNode analyses = json.get("recentAnalyses");
            if (analyses != null && analyses.isArray()) {
                for (JsonNode item : analyses) {
                    recent.add(new HistoryItem(
                            java.util.UUID.fromString(item.get("id").asText()),
                            item.path("paperName").asText(),
                            item.path("subject").asText(),
                            java.time.Instant.parse(item.path("analyzedAt").asText()),
                            item.path("totalQuestions").asInt(),
                            item.path("easy").asLong(),
                            item.path("medium").asLong(),
                            item.path("hard").asLong()
                    ));
                }
            }

            return new DashboardSummary(
                    json.path("totalPapers").asLong(),
                    json.path("totalQuestions").asLong(),
                    json.path("easy").asLong(),
                    json.path("medium").asLong(),
                    json.path("hard").asLong(),
                    bloomLevels,
                    recent
            );
        });
    }
}
