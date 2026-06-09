package com.qaagent.backend.exception;

/**
 * Base exception for all agent-backend business errors.
 *
 * Extend this class to create more specific exceptions (e.g., PathTraversalException).
 * The GlobalExceptionHandler catches AgentException and maps it to HTTP 400.
 */
public class AgentException extends RuntimeException {

    public AgentException(String message) {
        super(message);
    }

    public AgentException(String message, Throwable cause) {
        super(message, cause);
    }
}
