package com.qaagent.backend.rag.dto;

/**
 * Summary of one ingested document returned by GET /api/rag/documents.
 *
 * chunks    — number of vector chunks stored for this document
 * createdAt — ISO-8601 timestamp of the first chunk's creation
 */
public record DocumentInfo(
        String documentName,
        String documentType,
        String fileName,
        int chunks,
        String createdAt
) {}
