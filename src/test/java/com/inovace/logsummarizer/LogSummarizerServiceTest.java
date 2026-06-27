package com.inovace.logsummarizer;

import com.inovace.logsummarizer.model.LogEntry;
import com.inovace.logsummarizer.model.SummarizeRequest;
import com.inovace.logsummarizer.model.SummarizeResponse;
import com.inovace.logsummarizer.service.GeminiService;
import com.inovace.logsummarizer.service.LogSummarizerService;
import com.inovace.logsummarizer.service.PromptBuilderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogSummarizerServiceTest {

    @Mock
    private PromptBuilderService promptBuilderService;

    @Mock
    private GeminiService geminiService;

    @InjectMocks
    private LogSummarizerService logSummarizerService;

    private List<LogEntry> sampleLogs;

    @BeforeEach
    void setUp() {
        sampleLogs = List.of(
                LogEntry.builder()
                        .timestamp("2025-10-15T10:00:05Z")
                        .level("ERROR")
                        .service("payment-service")
                        .message("Database connection timed out after 3001ms")
                        .build(),
                LogEntry.builder()
                        .timestamp("2025-10-15T10:00:06Z")
                        .level("ERROR")
                        .service("payment-service")
                        .message("Failed to process payment due to upstream service unavailability")
                        .build(),
                LogEntry.builder()
                        .timestamp("2025-10-15T10:00:07Z")
                        .level("WARN")
                        .service("api-gateway")
                        .message("High latency detected on payment-service: 5200ms")
                        .build()
        );
    }

    @Test
    void summarize_shouldReturnEnrichedResponse() {
        // Arrange
        SummarizeRequest request = new SummarizeRequest(sampleLogs);

        SummarizeResponse mockGeminiResponse = SummarizeResponse.builder()
                .summary("A database connectivity issue in payment-service is causing cascading failures.")
                .keyErrorSignatures(List.of(
                        "Database connection timed out after 3001ms",
                        "Failed to process payment due to upstream service unavailability"
                ))
                .recommendation("Investigate database load and network latency for payment-service.")
                .build();

        when(promptBuilderService.buildPrompt(anyList())).thenReturn("mocked prompt");
        when(geminiService.callGemini(anyString())).thenReturn(mockGeminiResponse);

        // Act
        SummarizeResponse result = logSummarizerService.summarize(request);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getSummary()).isNotBlank();
        assertThat(result.getKeyErrorSignatures()).hasSize(2);
        assertThat(result.getAnalyzedLogCount()).isEqualTo(3);
        assertThat(result.getSeverityBreakdown()).isNotNull();
        assertThat(result.getSeverityBreakdown().getError()).isEqualTo(2);
        assertThat(result.getSeverityBreakdown().getWarn()).isEqualTo(1);

        verify(promptBuilderService, times(1)).buildPrompt(sampleLogs);
        verify(geminiService, times(1)).callGemini("mocked prompt");
    }

    @Test
    void summarize_shouldBuildCorrectSeverityBreakdown() {
        // Arrange
        List<LogEntry> mixedLogs = List.of(
                LogEntry.builder().timestamp("T1").level("ERROR").service("svc").message("e1").build(),
                LogEntry.builder().timestamp("T2").level("ERROR").service("svc").message("e2").build(),
                LogEntry.builder().timestamp("T3").level("WARN").service("svc").message("w1").build(),
                LogEntry.builder().timestamp("T4").level("INFO").service("svc").message("i1").build()
        );

        SummarizeRequest request = new SummarizeRequest(mixedLogs);

        when(promptBuilderService.buildPrompt(anyList())).thenReturn("prompt");
        when(geminiService.callGemini(anyString())).thenReturn(
                SummarizeResponse.builder().summary("ok").recommendation("ok").build()
        );

        // Act
        SummarizeResponse result = logSummarizerService.summarize(request);

        // Assert
        assertThat(result.getSeverityBreakdown().getError()).isEqualTo(2);
        assertThat(result.getSeverityBreakdown().getWarn()).isEqualTo(1);
        assertThat(result.getSeverityBreakdown().getInfo()).isEqualTo(1);
        assertThat(result.getSeverityBreakdown().getDebug()).isEqualTo(0);
    }
}
