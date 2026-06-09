package com.qaagent.backend.rag.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/rag/ingest-text
 *
 * Example:
 * {
 *   "documentName": "payment-api-doc",
 *   "content": "The Payment API allows users to initiate credit card payments..."
 * }
 */
public record DocumentUploadRequest(

        @NotBlank(message = "documentName must not be blank")
        String documentName,

        @NotBlank(message = "content must not be blank")
        String content,

        String documentType   // optional — API_SPEC | REQUIREMENT | TEST_CASE | FRAMEWORK_DOC | BUG_HISTORY | OTHER
) {}
