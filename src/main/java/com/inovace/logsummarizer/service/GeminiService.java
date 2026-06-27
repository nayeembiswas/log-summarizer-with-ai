package com.inovace.logsummarizer.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inovace.logsummarizer.config.GeminiConfig;
import com.inovace.logsummarizer.exception.GeminiApiException;
import com.inovace.logsummarizer.model.SummarizeResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GeminiService {

    private final WebClient geminiWebClient;
    private final GeminiConfig geminiConfig;
    private final ObjectMapper objectMapper;

    /**
     * Calls the Gemini API with the engineered prompt.
     * Uses WebClient (non-blocking) but blocks at the service boundary
     * since the controller is synchronous MVC (not reactive).
     */
    public SummarizeResponse callGemini(String prompt) {
        String url = geminiConfig.getApiUrl() + "?key=" + geminiConfig.getApiKey();
        Map<String, Object> requestBody = buildRequestBody(prompt);

        log.info("Calling Gemini API...");

        String responseBody = geminiWebClient
                .post()
                .uri(url)
                .bodyValue(requestBody)
                .retrieve()
                // Handle 4xx errors
                .onStatus(
                        status -> status.is4xxClientError(),
                        response -> response.bodyToMono(String.class).flatMap(body -> {
                            log.error("Gemini 4xx error ({}): {}", response.statusCode(), body);
                            if (response.statusCode() == HttpStatus.UNAUTHORIZED) {
                                return Mono.error(new GeminiApiException(
                                        "Invalid Gemini API key. Please check your GEMINI_API_KEY.", 401));
                            }
                            if (response.statusCode() == HttpStatus.TOO_MANY_REQUESTS) {
                                return Mono.error(new GeminiApiException(
                                        "Gemini API rate limit exceeded. Please try again later.", 429));
                            }
                            return Mono.error(new GeminiApiException(
                                    "Gemini API client error: " + response.statusCode(), response.statusCode().value()));
                        })
                )
                // Handle 5xx errors
                .onStatus(
                        status -> status.is5xxServerError(),
                        response -> {
                            log.error("Gemini 5xx error: {}", response.statusCode());
                            return Mono.error(new GeminiApiException(
                                    "Gemini API is currently unavailable. Please try again later.", 503));
                        }
                )
                .bodyToMono(String.class)
                // Timeout safety net (on top of Netty-level timeout)
                .timeout(
                        Duration.ofSeconds(geminiConfig.getTimeoutSeconds()),
                        Mono.error(new GeminiApiException(
                                "Connection to Gemini API timed out. Please try again.", 504))
                )
                // Handle connection-level errors (DNS failure, refused, etc.)
                .onErrorMap(
                        WebClientRequestException.class,
                        ex -> new GeminiApiException(
                                "Could not connect to Gemini API: " + ex.getMessage(), 504)
                )
                .block();

        log.info("Gemini API responded successfully.");
        return parseGeminiResponse(responseBody);
    }

    /**
     * Builds the Gemini API request payload.
     * responseMimeType: "application/json" tells Gemini to return pure JSON.
     */
    private Map<String, Object> buildRequestBody(String prompt) {
        return Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                ),
                "generationConfig", Map.of(
                        "temperature", geminiConfig.getTemperature(),
                        "maxOutputTokens", geminiConfig.getMaxOutputTokens(),
                        "responseMimeType", "application/json"
                )
        );
    }

    /**
     * Parses Gemini's response envelope and extracts the structured JSON content.
     * Gemini wraps the actual response inside: candidates[0].content.parts[0].text
     */
    private SummarizeResponse parseGeminiResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);

            JsonNode candidates = root.path("candidates");

            if (!candidates.isArray() || candidates.isEmpty()) {
                log.error("Gemini returned no candidates. Response: {}", responseBody);
                throw new GeminiApiException(
                        "Gemini returned no response.",
                        502
                );
            }

            JsonNode candidate = candidates.get(0);

            String finishReason = candidate.path("finishReason").asText("");

            switch (finishReason) {
                case "MAX_TOKENS":
                    log.error("Gemini response truncated because max tokens were reached. Response: {}", responseBody);
                    throw new GeminiApiException(
                            "AI response exceeded the maximum output token limit. Please increase maxOutputTokens.",
                            502
                    );

                case "SAFETY":
                    log.error("Gemini blocked the response due to safety filters.");
                    throw new GeminiApiException(
                            "AI response was blocked by safety filters.",
                            502
                    );

                case "RECITATION":
                    log.error("Gemini stopped because of recitation.");
                    throw new GeminiApiException(
                            "AI response could not be generated due to recitation restrictions.",
                            502
                    );

                default:
                    // STOP, FINISH_REASON_UNSPECIFIED, etc.
                    break;
            }

            JsonNode textNode = candidate
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text");

            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                log.error("Gemini returned no text. Response: {}", responseBody);
                throw new GeminiApiException(
                        "Gemini returned an empty response.",
                        502
                );
            }

            String jsonText = textNode.asText().trim();

            // Remove markdown code fences if Gemini ignores responseMimeType
            if (jsonText.startsWith("```")) {
                jsonText = jsonText
                        .replaceAll("^```json\\s*", "")
                        .replaceAll("^```\\s*", "")
                        .replaceAll("\\s*```$", "")
                        .trim();
            }

            log.debug("Gemini JSON:\n{}", jsonText);

            SummarizeResponse parsed;

            try {
                parsed = objectMapper.readValue(jsonText, SummarizeResponse.class);
            } catch (JsonProcessingException e) {
                log.error("Gemini returned malformed JSON:\n{}", jsonText, e);
                throw new GeminiApiException(
                        "Gemini returned malformed JSON.",
                        502
                );
            }

            if (parsed.getSummary() == null || parsed.getSummary().isBlank()) {
                throw new GeminiApiException(
                        "Gemini returned an empty summary.",
                        502
                );
            }

            return parsed;

        } catch (GeminiApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to parse Gemini response.", ex);
            throw new GeminiApiException(
                    "Failed to parse Gemini response.",
                    502
            );
        }
    }
}
