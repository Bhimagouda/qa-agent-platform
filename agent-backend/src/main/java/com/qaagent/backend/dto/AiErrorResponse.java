package com.qaagent.backend.dto;

/**
 * Error envelope returned when an AI provider call fails.
 *
 * Example JSON:
 * {
 *   "error":    "AI_PROVIDER_FAILED",
 *   "message":  "GEMINI_API_KEY environment variable is not set",
 *   "provider": "gemini"
 * }
 */
public record AiErrorResponse(
        String error,
        String message,
        String provider
) {}
