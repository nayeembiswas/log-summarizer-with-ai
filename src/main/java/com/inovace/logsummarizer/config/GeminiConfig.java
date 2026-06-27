package com.inovace.logsummarizer.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "gemini")
public class GeminiConfig {

    /**
     * Gemini API key — injected from GEMINI_API_KEY environment variable.
     * Never hardcode this value.
     */
    private String apiKey;

    private String apiUrl;

    /** HTTP timeout in seconds for Gemini API calls */
    private int timeoutSeconds;

    /**
     * Controls randomness. 0.0 = deterministic, 1.0 = very creative.
     * Low value (0.2) is intentional for factual log analysis.
     */
    private double temperature;

    private int maxOutputTokens;
}
