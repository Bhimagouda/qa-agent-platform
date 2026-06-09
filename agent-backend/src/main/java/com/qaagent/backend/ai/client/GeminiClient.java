package com.qaagent.backend.ai.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qaagent.backend.config.AiConfig;
import com.qaagent.backend.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Calls the Google Gemini generateContent API.
 *
 * API key:  injected from GEMINI_API_KEY in .env (loaded by spring-dotenv) or OS env var.
 * Model:    read from ai.model.gemini in application.yml.
 * Endpoint: https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent
 *
 * The API key is never logged.
 */
@Component
public class GeminiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);
    private static final String BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String PROVIDER = "gemini";

    private final AiConfig aiConfig;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public GeminiClient(AiConfig aiConfig,
                        @Value("${GEMINI_API_KEY:}") String apiKey) {
        this.aiConfig = aiConfig;
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(aiConfig.getTimeoutSeconds()))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public String generate(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiProviderException(
                    "MISSING_API_KEY",
                    "GEMINI_API_KEY is not set. Add it to agent-backend/.env file.",
                    PROVIDER
            );
        }

        String model = aiConfig.getModel().getGemini();
        // Key is appended as a query param — never put it in a log statement.
        String url = BASE_URL + model + ":generateContent?key=" + apiKey;

        log.info("[AI] provider={} model={} | Request started", PROVIDER, model);

        try {
            String requestBody = buildRequestBody(prompt);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(aiConfig.getTimeoutSeconds()))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.error("[AI] provider={} | Non-200 response: HTTP {}", PROVIDER, response.statusCode());
                // Use RATE_LIMITED code for 429 so AiClientRouter can detect and fall back
                String errorCode = response.statusCode() == 429 ? "RATE_LIMITED" : "API_ERROR";
                throw new AiProviderException(errorCode, buildErrorMessage(response.statusCode()), PROVIDER);
            }

            String text = extractText(response.body());
            log.info("[AI] provider={} model={} | Request completed successfully", PROVIDER, model);
            return text;

        } catch (AiProviderException e) {
            throw e; // already wrapped — re-throw as-is
        } catch (java.net.http.HttpTimeoutException e) {
            log.error("[AI] provider={} | Request timed out after {}s", PROVIDER, aiConfig.getTimeoutSeconds());
            throw new AiProviderException(
                    "TIMEOUT",
                    "Gemini API request timed out after " + aiConfig.getTimeoutSeconds() + " seconds.",
                    PROVIDER,
                    e
            );
        } catch (Exception e) {
            log.error("[AI] provider={} | Request failed: {}", PROVIDER, e.getMessage());
            throw new AiProviderException(
                    "REQUEST_FAILED",
                    "Failed to call Gemini API: " + e.getMessage(),
                    PROVIDER,
                    e
            );
        }
    }

    private String buildErrorMessage(int statusCode) {
        return switch (statusCode) {
            case 400 -> "Gemini API rejected the request (HTTP 400). The prompt may be malformed.";
            case 401 -> "Gemini API key is invalid or expired (HTTP 401). Check your GEMINI_API_KEY in .env.";
            case 403 -> "Gemini API key does not have permission to use this model (HTTP 403).";
            case 404 -> "Gemini model not found (HTTP 404). Check ai.model.gemini in application.yml.";
            case 429 -> "Gemini API rate limit reached (HTTP 429). You are on the free tier — wait a minute and try again.";
            case 500 -> "Gemini API internal server error (HTTP 500). Try again in a moment.";
            case 503 -> "Gemini API is temporarily unavailable (HTTP 503). Try again in a moment.";
            default  -> "Gemini API returned HTTP " + statusCode + ".";
        };
    }

    private String buildRequestBody(String prompt) throws Exception {
        Map<String, Object> body = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", prompt)))
                ),
                "generationConfig", Map.of(
                        "temperature",    aiConfig.getTemperature(),
                        "maxOutputTokens", aiConfig.getMaxOutputTokens()
                )
        );
        return objectMapper.writeValueAsString(body);
    }

    @SuppressWarnings("unchecked")
    private String extractText(String responseBody) throws Exception {
        Map<String, Object> responseMap =
                objectMapper.readValue(responseBody, Map.class);

        List<Map<String, Object>> candidates =
                (List<Map<String, Object>>) responseMap.get("candidates");

        if (candidates == null || candidates.isEmpty()) {
            throw new AiProviderException(
                    "EMPTY_RESPONSE",
                    "Gemini returned no candidates in the response.",
                    PROVIDER
            );
        }

        Map<String, Object> content =
                (Map<String, Object>) candidates.get(0).get("content");
        List<Map<String, Object>> parts =
                (List<Map<String, Object>>) content.get("parts");

        return (String) parts.get(0).get("text");
    }
}
