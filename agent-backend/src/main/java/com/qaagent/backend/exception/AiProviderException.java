package com.qaagent.backend.exception;

/**
 * Thrown when any AI provider call fails.
 *
 * errorCode  – machine-readable code (e.g. MISSING_API_KEY, API_ERROR, INVALID_JSON)
 * provider   – which provider failed (e.g. "gemini")
 *
 * Caught by GlobalExceptionHandler and mapped to an AiErrorResponse JSON body.
 */
public class AiProviderException extends RuntimeException {

    private final String errorCode;
    private final String provider;

    public AiProviderException(String errorCode, String message, String provider) {
        super(message);
        this.errorCode = errorCode;
        this.provider = provider;
    }

    public AiProviderException(String errorCode, String message, String provider, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.provider = provider;
    }

    public String getErrorCode() { return errorCode; }
    public String getProvider()  { return provider; }
}
