package com.qaagent.backend.ai.parser;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Converts the raw text returned by an AI provider into a GenerateTestCasesResponse.
 *
 * Handles common AI quirks:
 *  - Wrapping JSON in ```json ... ``` markdown fences
 *  - Adding explanation text before or after the JSON object
 */
@Component
public class AiResponseParser {

    private static final Logger log = LoggerFactory.getLogger(AiResponseParser.class);

    // FAIL_ON_UNKNOWN_PROPERTIES=false lets us tolerate extra fields the AI might add.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * Parses raw AI text into a GenerateTestCasesResponse.
     *
     * @param rawText  the raw string returned by the AI provider
     * @param provider provider name used in error messages (e.g. "gemini")
     * @throws AiProviderException if JSON cannot be found or deserialized
     */
    public GenerateTestCasesResponse parse(String rawText, String provider) {
        String cleaned = stripMarkdownFences(rawText);
        String json    = extractJsonObject(cleaned, provider);

        try {
            GenerateTestCasesResponse response =
                    objectMapper.readValue(json, GenerateTestCasesResponse.class);

            int count = response.testCases() != null ? response.testCases().size() : 0;
            log.info("[AI] parser | Parsed {} test cases successfully", count);
            return response;

        } catch (Exception e) {
            log.error("[AI] parser | JSON deserialization failed: {}", e.getMessage());
            throw new AiProviderException(
                    "INVALID_JSON",
                    "AI response could not be parsed into test cases: " + e.getMessage(),
                    provider
            );
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ──────────────────────────────────────────────────────────────────────────

    /** Removes ```json ... ``` or ``` ... ``` code fences that AI models sometimes add. */
    private String stripMarkdownFences(String text) {
        return text
                .replaceAll("(?s)```json\\s*", "")
                .replaceAll("(?s)```\\s*",      "")
                .trim();
    }

    /**
     * Locates the outermost JSON object { ... } in the text.
     * This tolerates any preamble or postamble the AI added before/after the JSON.
     */
    private String extractJsonObject(String text, String provider) {
        int start = text.indexOf('{');
        int end   = text.lastIndexOf('}');

        if (start == -1 || end == -1 || end <= start) {
            log.error("[AI] parser | No JSON object found in AI response");
            throw new AiProviderException(
                    "NO_JSON_FOUND",
                    "AI response did not contain a valid JSON object. " +
                    "Raw preview (first 200 chars): " + text.substring(0, Math.min(200, text.length())),
                    provider
            );
        }
        return text.substring(start, end + 1);
    }
}
