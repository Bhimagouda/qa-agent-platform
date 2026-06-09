package com.qaagent.backend.rag.dto;

import java.util.List;

/**
 * Response body for POST /api/rag/search
 *
 * Example:
 * {
 *   "query": "refund payment negative scenarios",
 *   "results": [
 *     {
 *       "documentName": "payment-api-doc",
 *       "chunkIndex": 2,
 *       "score": 0.91,
 *       "content": "Refund API accepts a transactionId..."
 *     }
 *   ]
 * }
 */
public record RagSearchResponse(
        String query,
        List<Result> results
) {
    /**
     * A single matched chunk from the vector store.
     *
     * score     — cosine similarity (0.0 to 1.0); higher = more relevant
     * chunkIndex — position of this chunk in its source document (0-based)
     */
    public record Result(
            String documentName,
            int chunkIndex,
            double score,
            String content
    ) {}
}
