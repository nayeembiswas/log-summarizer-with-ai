package com.inovace.logsummarizer.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogEntry {

    @NotBlank(message = "timestamp is required")
    private String timestamp;

    @NotBlank(message = "level is required")
    private String level;

    @NotBlank(message = "service is required")
    private String service;

    @NotBlank(message = "message is required")
    private String message;

    @JsonProperty("trace_id")
    private String traceId;

    @Override
    public String toString() {
        return String.format("[%s] [%s] [%s] %s%s",
                timestamp,
                level,
                service,
                message,
                traceId != null ? " (trace_id=" + traceId + ")" : ""
        );
    }
}
