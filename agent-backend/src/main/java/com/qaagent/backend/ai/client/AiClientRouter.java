package com.qaagent.backend.ai.client;

import com.qaagent.backend.config.AiConfig;
import com.qaagent.backend.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Routes AI requests to the configured primary provider and automatically falls
 * back to the other provider when the primary hits a rate limit or timeout.
 *
 * Fallback is triggered by these error codes: RATE_LIMITED, TIMEOUT, REQUEST_FAILED.
 * Auth errors (MISSING_API_KEY, API_ERROR for 401/403) are NOT retried — those need
 * config fixes, not a retry.
 *
 * Configured via ai.test-case-provider in application.yml:
 *   ai.test-case-provider: groq   → primary=Groq,   fallback=Gemini
 *   ai.test-case-provider: gemini → primary=Gemini, fallback=Groq
 */
@Component
public class AiClientRouter {

    private static final Logger log = LoggerFactory.getLogger(AiClientRouter.class);

    private static final Set<String> FALLBACK_CODES = Set.of("RATE_LIMITED", "TIMEOUT", "REQUEST_FAILED");

    private final AiConfig aiConfig;
    private final GeminiClient geminiClient;
    private final GroqClient groqClient;

    public AiClientRouter(AiConfig aiConfig, GeminiClient geminiClient, GroqClient groqClient) {
        this.aiConfig      = aiConfig;
        this.geminiClient  = geminiClient;
        this.groqClient    = groqClient;
    }

    public String generate(String prompt) {
        AiClient primary  = primary();
        AiClient fallback = fallback();
        String primaryName  = primaryName();
        String fallbackName = fallbackName();

        try {
            log.info("[AI] router | Using primary provider={}", primaryName);
            return primary.generate(prompt);
        } catch (AiProviderException e) {
            if (FALLBACK_CODES.contains(e.getErrorCode())) {
                log.warn("[AI] router | Primary provider={} failed with {} — switching to fallback provider={}",
                        primaryName, e.getErrorCode(), fallbackName);
                return fallback.generate(prompt);
            }
            // Non-retryable error (bad key, bad request) — surface it directly
            throw e;
        }
    }

    private AiClient primary() {
        return "groq".equalsIgnoreCase(aiConfig.getTestCaseProvider()) ? groqClient : geminiClient;
    }

    private AiClient fallback() {
        return "groq".equalsIgnoreCase(aiConfig.getTestCaseProvider()) ? geminiClient : groqClient;
    }

    private String primaryName() {
        return aiConfig.getTestCaseProvider();
    }

    private String fallbackName() {
        return "groq".equalsIgnoreCase(aiConfig.getTestCaseProvider()) ? "gemini" : "groq";
    }
}
