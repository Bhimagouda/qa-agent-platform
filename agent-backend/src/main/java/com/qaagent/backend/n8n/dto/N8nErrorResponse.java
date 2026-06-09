package com.qaagent.backend.n8n.dto;

/**
 * Nested error detail inside N8nAgentResponse.
 * Only present when status = "FAILED" due to a validation or runtime error.
 *
 * n8n Expression: {{ $json.error.code }} / {{ $json.error.message }}
 */
public record N8nErrorResponse(
        String code,
        String message
) {}
