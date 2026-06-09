package com.qaagent.backend.exception;

import com.qaagent.backend.dto.AiErrorResponse;
import com.qaagent.backend.dto.ErrorResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.stream.Collectors;

/**
 * Central place for turning exceptions into HTTP responses.
 * Every @RestController in the application is covered by this advice.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * AI provider failures (missing key, API error, invalid JSON from AI, timeout).
     * Returns 502 Bad Gateway because the failure is in an upstream dependency.
     */
    @ExceptionHandler(AiProviderException.class)
    public ResponseEntity<AiErrorResponse> handleAiProvider(AiProviderException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(new AiErrorResponse(
                        "AI_PROVIDER_FAILED",
                        ex.getMessage(),
                        ex.getProvider()
                ));
    }

    /** Path-traversal attempts → 403 Forbidden. */
    @ExceptionHandler(PathTraversalException.class)
    public ResponseEntity<ErrorResponse> handlePathTraversal(PathTraversalException ex) {
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse(403, "Path Traversal Detected", ex.getMessage()));
    }

    /** All other business errors → 400 Bad Request. */
    @ExceptionHandler(AgentException.class)
    public ResponseEntity<ErrorResponse> handleAgentException(AgentException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(400, "Agent Error", ex.getMessage()));
    }

    /** @Valid failures on @RequestBody fields (e.g. blank requirement). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(400, "Validation Failed", details));
    }

    /** Constraint violations at the service layer → 400 Bad Request. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraint(ConstraintViolationException ex) {
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(400, "Constraint Violation", ex.getMessage()));
    }

    /** File upload exceeds spring.servlet.multipart.max-file-size → 413. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(new ErrorResponse(413, "File Too Large",
                        "Uploaded file exceeds the maximum allowed size of 10MB"));
    }

    /** Safety net for any unexpected exception → 500 Internal Server Error. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse(500, "Internal Server Error", ex.getMessage()));
    }
}
