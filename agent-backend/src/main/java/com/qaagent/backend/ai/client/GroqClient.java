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
 * Calls the Groq chat completions API (OpenAI-compatible format).
 *
 * API key:  injected from GROQ_API_KEY in .env (loaded by spring-dotenv) or OS env var.
 * Model:    read from ai.model.groq in application.yml.
 * Endpoint: https://api.groq.com/openai/v1/chat/completions
 *
 * The API key is never logged.
 */
@Component
public class GroqClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(GroqClient.class);
    private static final String URL = "https://api.groq.com/openai/v1/chat/completions";
    private static final String PROVIDER = "groq";

    private final AiConfig aiConfig;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public GroqClient(AiConfig aiConfig,
                      @Value("${GROQ_API_KEY:}") String apiKey) {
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
                    "GROQ_API_KEY is not set. Add it to agent-backend/.env file.",
                    PROVIDER
            );
        }

        String model = aiConfig.getModel().getGroq();
        log.info("[AI] provider={} model={} | Request started", PROVIDER, model);

        try {
            String requestBody = buildRequestBody(prompt, model);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(URL))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(aiConfig.getTimeoutSeconds()))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.error("[AI] provider={} | Non-200 response: HTTP {}", PROVIDER, response.statusCode());
                String errorCode = response.statusCode() == 429 ? "RATE_LIMITED" : "API_ERROR";
                throw new AiProviderException(errorCode, buildErrorMessage(response.statusCode()), PROVIDER);
            }

            String text = extractText(response.body());
            log.info("[AI] provider={} model={} | Request completed successfully", PROVIDER, model);
            return text;

        } catch (AiProviderException e) {
            throw e;
        } catch (java.net.http.HttpTimeoutException e) {
            log.error("[AI] provider={} | Request timed out after {}s", PROVIDER, aiConfig.getTimeoutSeconds());
            throw new AiProviderException("TIMEOUT",
                    "Groq API request timed out after " + aiConfig.getTimeoutSeconds() + " seconds.",
                    PROVIDER, e);
        } catch (Exception e) {
            log.error("[AI] provider={} | Request failed: {}", PROVIDER, e.getMessage());
            throw new AiProviderException("REQUEST_FAILED",
                    "Failed to call Groq API: " + e.getMessage(), PROVIDER, e);
        }
    }

    private String buildRequestBody(String prompt, String model) throws Exception {
        Map<String, Object> body = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", aiConfig.getTemperature(),
                "max_tokens", aiConfig.getMaxOutputTokens()
        );
        return objectMapper.writeValueAsString(body);
    }

    @SuppressWarnings("unchecked")
    private String extractText(String responseBody) throws Exception {
        Map<String, Object> responseMap = objectMapper.readValue(responseBody, Map.class);
        List<Map<String, Object>> choices = (List<Map<String, Object>>) responseMap.get("choices");
        if (choices == null || choices.isEmpty()) {
            throw new AiProviderException("EMPTY_RESPONSE", "Groq returned no choices in the response.", PROVIDER);
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        return (String) message.get("content");
    }

    private String buildErrorMessage(int statusCode) {
        return switch (statusCode) {
            case 400 -> "Groq API rejected the request (HTTP 400). The prompt may be malformed.";
            case 401 -> "Groq API key is invalid or expired (HTTP 401). Check your GROQ_API_KEY in .env.";
            case 403 -> "Groq API key does not have permission to use this model (HTTP 403).";
            case 404 -> "Groq model not found (HTTP 404). Check ai.model.groq in application.yml.";
            case 429 -> "Groq API rate limit reached (HTTP 429). Wait a moment and try again.";
            case 500 -> "Groq API internal server error (HTTP 500). Try again in a moment.";
            case 503 -> "Groq API is temporarily unavailable (HTTP 503). Try again in a moment.";
            default  -> "Groq API returned HTTP " + statusCode + ".";
        };
    }
}
