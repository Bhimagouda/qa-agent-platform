package com.qaagent.backend.rag.vector;

import com.qaagent.backend.rag.dto.DocumentInfo;
import com.qaagent.backend.rag.dto.DocumentIngestResponse;
import com.qaagent.backend.rag.dto.IngestRequest;
import com.qaagent.backend.rag.dto.RagHealthResponse;
import com.qaagent.backend.rag.dto.RagSearchResponse;

import java.util.List;

/**
 * Abstraction over the vector store used for RAG.
 *
 * Two implementations exist:
 *   - InMemoryVectorStoreService  — active when rag.store-type=in-memory (or not set)
 *   - QdrantVectorStoreService    — active when rag.store-type=qdrant
 *
 * Both implementations handle the full RAG pipeline:
 *   ingest  → chunk → embed → store
 *   search  → embed query → cosine search → return ranked results
 */
public interface VectorStoreService {

    /**
     * Splits text into chunks, embeds each chunk, and stores them.
     * Extra metadata (documentType, fileName, fileExtension) is stored per chunk.
     * Documents survive app restarts when using QdrantVectorStoreService.
     */
    DocumentIngestResponse ingest(IngestRequest request);

    /**
     * Embeds the query and returns the top-N most similar chunks.
     */
    RagSearchResponse search(String query, int maxResults);

    /**
     * Same as search but returns a flat list of Result records.
     * Used internally by RagContextService to build AI prompt context.
     */
    List<RagSearchResponse.Result> findRelevant(String query, int maxResults);

    /**
     * Returns a deduplicated list of all ingested documents with their metadata.
     * For Qdrant: scrolls the collection and groups chunks by documentName.
     * For in-memory: returns from an in-memory registry updated on each ingest.
     */
    List<DocumentInfo> listDocuments();

    /**
     * Deletes all chunks belonging to the given documentName.
     * For Qdrant: uses filter-based deletion.
     * For in-memory: throws AgentException (not supported).
     */
    void deleteDocument(String documentName);

    /**
     * Removes ALL stored vectors.
     * For Qdrant: deletes and recreates the collection.
     * For in-memory: replaces the store with a fresh empty instance.
     */
    void clear();

    /**
     * Returns health information about the vector store.
     */
    RagHealthResponse health();
}
