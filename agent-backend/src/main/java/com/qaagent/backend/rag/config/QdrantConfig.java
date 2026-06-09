package com.qaagent.backend.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the "qdrant" section of application.yml into a plain Java object.
 *
 * application.yml:
 *   qdrant:
 *     host: localhost
 *     port: 6334           # gRPC port — used by langchain4j QdrantEmbeddingStore
 *     rest-port: 6333      # REST API port — used for collection management and health checks
 *     collection-name: qa_knowledge_base
 *
 * This class is discovered automatically because AgentBackendApplication
 * has @ConfigurationPropertiesScan on it.
 */
@ConfigurationProperties(prefix = "qdrant")
public class QdrantConfig {

    private String host = "localhost";
    private int port = 6334;
    private int restPort = 6333;
    private String collectionName = "qa_knowledge_base";

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public int getRestPort() { return restPort; }
    public void setRestPort(int restPort) { this.restPort = restPort; }

    public String getCollectionName() { return collectionName; }
    public void setCollectionName(String collectionName) { this.collectionName = collectionName; }
}
