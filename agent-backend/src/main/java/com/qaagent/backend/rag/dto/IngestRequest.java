package com.qaagent.backend.rag.dto;

/**
 * Unified ingest request used by both text and file ingestion paths.
 *
 * Fields:
 *   documentName  — unique key for this document in the vector store
 *   content       — plain text to chunk, embed, and store
 *   documentType  — optional tag (API_SPEC, REQUIREMENT, TEST_CASE, FRAMEWORK_DOC, BUG_HISTORY, OTHER)
 *   fileName      — original file name, e.g. "swagger.json" (null for plain text ingest)
 *   fileExtension — e.g. "json", "pdf" (null for plain text ingest)
 */
public record IngestRequest(
        String documentName,
        String content,
        String documentType,
        String fileName,
        String fileExtension
) {
    /**
     * Convenience factory for POST /api/rag/ingest-text (no file metadata).
     */
    public static IngestRequest fromText(String documentName, String content) {
        return new IngestRequest(documentName, content, "OTHER", null, null);
    }
}
