package com.qaagent.backend.rag.config;

import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RAG (Retrieval-Augmented Generation) configuration.
 *
 * Binds the "rag" section from application.yml and registers the shared
 * EmbeddingModel bean used by both vector store implementations.
 *
 * application.yml:
 *   rag:
 *     store-type: qdrant    # qdrant | in-memory  (defaults to in-memory if not set)
 *     enabled: true
 *     max-results: 5
 *     max-chunk-size: 800
 *     max-overlap: 100
 *
 * The EmbeddingStore bean has been removed from here.
 * It now lives inside the VectorStoreService implementations:
 *   - InMemoryVectorStoreService  (active when store-type=in-memory or not set)
 *   - QdrantVectorStoreService    (active when store-type=qdrant)
 */
@Configuration
@ConfigurationProperties(prefix = "rag")
public class RagConfig {

    private boolean enabled = true;
    private int maxResults = 5;
    private int maxChunkSize = 800;
    private int maxOverlap = 100;
    private double minScore = 0.3;

    /**
     * The local embedding model — shared by all vector store implementations.
     * AllMiniLmL6V2 is a 22M-parameter sentence-transformer (quantized, ~30MB).
     * Runs fully on CPU in-process — no API key or internet connection needed.
     * Always produces 384-dimensional vectors.
     */
    @Bean
    public EmbeddingModel embeddingModel() {
        return new AllMiniLmL6V2QuantizedEmbeddingModel();
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getMaxResults() { return maxResults; }
    public void setMaxResults(int maxResults) { this.maxResults = maxResults; }

    public int getMaxChunkSize() { return maxChunkSize; }
    public void setMaxChunkSize(int maxChunkSize) { this.maxChunkSize = maxChunkSize; }

    public int getMaxOverlap() { return maxOverlap; }
    public void setMaxOverlap(int maxOverlap) { this.maxOverlap = maxOverlap; }

    public double getMinScore() { return minScore; }
    public void setMinScore(double minScore) { this.minScore = minScore; }
}
