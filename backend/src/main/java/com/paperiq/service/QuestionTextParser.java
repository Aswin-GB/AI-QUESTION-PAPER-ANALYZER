package com.paperiq.service;

import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class QuestionTextParser {
    private static final Pattern NUMBERED = Pattern.compile("(?m)^\\s*(?:Q(?:uestion)?\\s*)?\\d{1,2}\\s*[.)\\-:]\\s+");
    public List<String> split(String text) {
        if (text == null || text.isBlank()) return List.of();
        Matcher matcher = NUMBERED.matcher(text);
        List<Integer> starts = new ArrayList<>();
        while (matcher.find()) starts.add(matcher.start());
        List<String> result = new ArrayList<>();
        if (!starts.isEmpty()) {
            for (int i = 0; i < starts.size(); i++) {
                int start = starts.get(i);
                int end = i + 1 < starts.size() ? starts.get(i + 1) : text.length();
                String question = text.substring(start, end).replaceFirst("^\\s*(?:Q(?:uestion)?\\s*)?\\d{1,2}\\s*[.)\\-:]\\s*", "").trim();
                if (!question.isBlank()) result.add(question);
            }
        } else {
            for (String line : text.split("\\r?\\n")) {
                String candidate = line.trim();
                if (candidate.length() > 18 && (candidate.endsWith("?") || candidate.matches("(?i)^(define|explain|describe|discuss|compare|analyze|analyse|write|design|state|list|calculate|derive|what|how|why)\\b.*")))
                    result.add(candidate);
            }
            if (result.isEmpty() && text.trim().length() >= 10) result.add(text.trim());
        }
        return result.stream().limit(100).toList();
    }
}
