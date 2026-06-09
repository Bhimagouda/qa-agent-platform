package com.qaagent.backend.rag.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/rag/search
 *
 * Example:
 * {
 *   "query": "refund payment negative scenarios",
 *   "maxResults": 5
 * }
 */
public record RagSearchRequest(

        @NotBlank(message = "query must not be blank")
        String query,

        int maxResults
) {
    // Default maxResults to 5 if caller sends 0 or negative
    public int maxResults() {
        return maxResults > 0 ? maxResults : 5;
    }
}
