package com.qaagent.backend.rag.dto;

/**
 * Response body for GET /api/rag/health
 *
 * Example:
 * {
 *   "storeType": "qdrant",
 *   "healthy": true,
 *   "collectionName": "qa_knowledge_base",
 *   "documentsCount": 42
 * }
 *
 * storeType     — "qdrant" or "in-memory" (matches rag.store-type in application.yml)
 * healthy       — false means Qdrant is unreachable or the collection is missing
 * collectionName — the Qdrant collection name (or "in-memory" for the in-memory store)
 * documentsCount — number of vector points stored (chunks, not raw documents);
 *                  -1 means the store does not expose a count
 */
public record RagHealthResponse(
        String storeType,
        boolean healthy,
        String collectionName,
        long documentsCount
) {}
