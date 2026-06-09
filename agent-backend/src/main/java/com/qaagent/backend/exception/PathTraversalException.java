package com.qaagent.backend.exception;

/**
 * Thrown when a caller supplies a relative path that attempts to escape
 * the configured automation framework root (e.g., "../../etc/passwd").
 *
 * The GlobalExceptionHandler maps this to HTTP 403 Forbidden.
 */
public class PathTraversalException extends AgentException {

    public PathTraversalException(String relativePath) {
        super("Path traversal detected – rejected path: " + relativePath);
    }
}
