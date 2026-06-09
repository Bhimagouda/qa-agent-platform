package com.qaagent.backend.rag.dto;

/**
 * Response body for POST /api/rag/ingest-text
 *
 * Example:
 * {
 *   "documentName": "payment-api-doc",
 *   "chunksCreated": 5,
 *   "status": "INGESTED"
 * }
 */
public record DocumentIngestResponse(
        String documentName,
        int chunksCreated,
        String status
) {}
