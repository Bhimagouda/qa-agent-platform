package com.qaagent.backend.rag.service;

import com.qaagent.backend.rag.dto.RagSearchRequest;
import com.qaagent.backend.rag.dto.RagSearchResponse;
import com.qaagent.backend.rag.vector.VectorStoreService;
import org.springframework.stereotype.Service;

/**
 * Searches the vector store for chunks semantically similar to a query.
 *
 * This service is a thin wrapper that delegates to VectorStoreService.
 * The actual embedding and cosine-similarity search happens in:
 *   - InMemoryVectorStoreService  (when rag.store-type=in-memory)
 *   - QdrantVectorStoreService    (when rag.store-type=qdrant)
 *
 * This class exists to keep the controller layer stable — RagController only
 * depends on RagSearchService, not on VectorStoreService directly.
 */
@Service
public class RagSearchService {

    private final VectorStoreService vectorStoreService;

    public RagSearchService(VectorStoreService vectorStoreService) {
        this.vectorStoreService = vectorStoreService;
    }

    public RagSearchResponse search(RagSearchRequest request) {
        return vectorStoreService.search(request.query(), request.maxResults());
    }
}
