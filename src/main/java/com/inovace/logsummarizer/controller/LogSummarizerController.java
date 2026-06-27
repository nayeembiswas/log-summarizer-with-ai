package com.inovace.logsummarizer.controller;

import com.inovace.logsummarizer.model.SummarizeRequest;
import com.inovace.logsummarizer.model.SummarizeResponse;
import com.inovace.logsummarizer.service.LogSummarizerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class LogSummarizerController {

    private final LogSummarizerService logSummarizerService;

    /**
     * POST /summarize-logs
     * Matches the assignment specification exactly.
     */
    @PostMapping("/summarize-logs")
    public ResponseEntity<SummarizeResponse> summarizeLogs(
            @Valid @RequestBody SummarizeRequest request) {

        log.info("Received /summarize-logs request with {} log entries", request.getLogs().size());

        SummarizeResponse response = logSummarizerService.summarize(request);

        return ResponseEntity.ok(response);
    }

    /**
     * GET /health — used by Docker healthcheck.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "log-summarizer"
        ));
    }
}
