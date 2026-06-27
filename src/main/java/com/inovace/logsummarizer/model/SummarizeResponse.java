package com.inovace.logsummarizer.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SummarizeResponse {

    private String summary;

    @JsonProperty("key_error_signatures")
    private List<String> keyErrorSignatures;

    private String recommendation;

    @JsonProperty("analyzed_log_count")
    private int analyzedLogCount;

    @JsonProperty("severity_breakdown")
    private SeverityBreakdown severityBreakdown;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SeverityBreakdown {
        private long error;
        private long warn;
        private long info;
        private long debug;
    }
}
