package com.inovace.logsummarizer.service;

import com.inovace.logsummarizer.model.LogEntry;
import com.inovace.logsummarizer.model.SummarizeRequest;
import com.inovace.logsummarizer.model.SummarizeResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LogSummarizerService {

    private final PromptBuilderService promptBuilderService;
    private final GeminiService geminiService;

    /**
     * Main entry point: receives log entries, sends to Gemini, returns structured summary.
     */
    public SummarizeResponse summarize(SummarizeRequest request) {
        List<LogEntry> logs = request.getLogs();

        log.info("Starting log analysis for {} log entries", logs.size());

        // Build the engineered prompt
        String prompt = promptBuilderService.buildPrompt(logs);
        log.debug("Generated prompt length: {} characters", prompt.length());

        // Call Gemini API
        SummarizeResponse response = geminiService.callGemini(prompt);

        // Enrich response with metadata
        response.setAnalyzedLogCount(logs.size());
        response.setSeverityBreakdown(buildSeverityBreakdown(logs));

        log.info("Log analysis complete. Summary generated successfully.");
        return response;
    }

    private SummarizeResponse.SeverityBreakdown buildSeverityBreakdown(List<LogEntry> logs) {
        Map<String, Long> counts = logs.stream()
                .collect(Collectors.groupingBy(
                        log -> log.getLevel().toUpperCase(),
                        Collectors.counting()
                ));

        return SummarizeResponse.SeverityBreakdown.builder()
                .error(counts.getOrDefault("ERROR", 0L))
                .warn(counts.getOrDefault("WARN", 0L))
                .info(counts.getOrDefault("INFO", 0L))
                .debug(counts.getOrDefault("DEBUG", 0L))
                .build();
    }
}
