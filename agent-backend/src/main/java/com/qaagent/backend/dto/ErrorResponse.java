package com.qaagent.backend.dto;

/**
 * Standard error envelope returned by the GlobalExceptionHandler.
 *
 * Every error response from this service has the same shape, making
 * it easy for clients to parse failures consistently.
 *
 * Example JSON:
 * {
 *   "status":  403,
 *   "error":   "Path Traversal Detected",
 *   "message": "Relative path must not contain '..'"
 * }
 */
public record ErrorResponse(
        int status,
        String error,
        String message
) {}
