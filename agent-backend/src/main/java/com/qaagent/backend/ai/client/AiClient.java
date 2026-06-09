package com.qaagent.backend.ai.client;

/**
 * Contract for every AI provider client.
 *
 * Implementations (e.g. GeminiClient) receive a plain-text prompt and return
 * the raw text response from the provider. Parsing and validation happen
 * in separate classes so providers are interchangeable.
 */
public interface AiClient {

    /**
     * Sends {@code prompt} to the AI provider and returns the raw text output.
     *
     * @throws com.qaagent.backend.exception.AiProviderException on any failure
     *         (missing key, non-200 response, timeout, network error)
     */
    String generate(String prompt);
}
