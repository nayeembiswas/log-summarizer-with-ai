package com.inovace.logsummarizer.service;

import com.inovace.logsummarizer.model.LogEntry;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PromptBuilderService {

    /**
     * Builds a carefully engineered prompt for Gemini to analyze log entries.
     * The prompt is designed to:
     * 1. Give Gemini clear context about its role
     * 2. Provide structured log data
     * 3. Ask for specific analysis (anomalies, patterns, causal relationships)
     * 4. Enforce a strict JSON response format
     */
    public String buildPrompt(List<LogEntry> logs) {
        String formattedLogs = formatLogs(logs);
        String severitySummary = buildSeveritySummary(logs);

        return """
                You are an expert Site Reliability Engineer (SRE) and log analysis specialist.
                Your task is to analyze the following application logs and identify anomalies,
                patterns, and potential root causes.
                
                ## Log Statistics
                %s
                
                ## Raw Log Entries
                ```
                %s
                ```
                
                ## Analysis Instructions
                Carefully analyze the logs above and identify:
                1. **Recurring errors**: Same error messages or patterns appearing multiple times
                2. **Unusual patterns**: Unexpected spikes, sudden appearance of new error types
                3. **Causal relationships**: Events that likely triggered other events
                   (e.g., "database timeouts caused payment failures")
                4. **Affected services**: Which microservices are impacted
                5. **Severity assessment**: How critical is the situation
                
                ## Response Format
                You MUST respond with ONLY a valid JSON object. Do not include any markdown,
                code blocks, or explanatory text outside the JSON. Use this exact structure:
                
                {
                  "summary": "A concise 2-3 sentence human-readable description of the main issues found",
                  "key_error_signatures": ["exact error pattern 1", "exact error pattern 2"],
                  "recommendation": "Specific, actionable steps the engineering team should take immediately"
                }
                
                Rules:
                - "summary" must be clear and non-technical enough for a manager to understand
                - "key_error_signatures" must list the exact recurring error messages or patterns found
                - "recommendation" must be specific and actionable (not generic advice)
                - If no anomalies are found, state that clearly in the summary
                - Do NOT include any text before or after the JSON object
                """.formatted(severitySummary, formattedLogs);
    }

    private String formatLogs(List<LogEntry> logs) {
        return logs.stream()
                .map(LogEntry::toString)
                .collect(Collectors.joining("\n"));
    }

    private String buildSeveritySummary(List<LogEntry> logs) {
        Map<String, Long> countByLevel = logs.stream()
                .collect(Collectors.groupingBy(
                        log -> log.getLevel().toUpperCase(),
                        Collectors.counting()
                ));

        Map<String, Long> countByService = logs.stream()
                .collect(Collectors.groupingBy(
                        LogEntry::getService,
                        Collectors.counting()
                ));

        return String.format(
                "Total logs: %d | ERROR: %d | WARN: %d | INFO: %d | DEBUG: %d\nServices involved: %s",
                logs.size(),
                countByLevel.getOrDefault("ERROR", 0L),
                countByLevel.getOrDefault("WARN", 0L),
                countByLevel.getOrDefault("INFO", 0L),
                countByLevel.getOrDefault("DEBUG", 0L),
                countByService.entrySet().stream()
                        .map(e -> e.getKey() + "(" + e.getValue() + " logs)")
                        .collect(Collectors.joining(", "))
        );
    }
}
