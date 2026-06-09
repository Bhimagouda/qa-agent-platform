package com.qaagent.backend.rag.vector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qaagent.backend.rag.config.QdrantConfig;
import com.qaagent.backend.rag.config.RagConfig;
import com.qaagent.backend.rag.dto.DocumentInfo;
import com.qaagent.backend.rag.dto.DocumentIngestResponse;
import com.qaagent.backend.rag.dto.IngestRequest;
import com.qaagent.backend.rag.dto.RagHealthResponse;
import com.qaagent.backend.rag.dto.RagSearchResponse;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.qdrant.QdrantEmbeddingStore;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Qdrant-backed vector store implementation.
 *
 * Active when:  rag.store-type=qdrant   (set explicitly in application.yml)
 *
 * Documents survive application restarts because Qdrant stores them on disk.
 * The Qdrant container must be running before starting the backend:
 *   docker-compose up -d qdrant
 *
 * How it works:
 *   - Collection management (create, delete, list, scroll, filter-delete) uses Qdrant REST API port 6333.
 *   - Embedding storage uses LangChain4j QdrantEmbeddingStore via gRPC port 6334.
 *   - Search uses the Qdrant REST search API to avoid a LangChain4j 0.35.0 cosine-recompute bug.
 *   - The local AllMiniLmL6V2 model embeds text into 384-dimensional vectors.
 */
@Service
@ConditionalOnProperty(name = "rag.store-type", havingValue = "qdrant")
public class QdrantVectorStoreService implements VectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(QdrantVectorStoreService.class);

    // AllMiniLmL6V2QuantizedEmbeddingModel always produces 384-dimensional vectors.
    private static final int EMBEDDING_DIMENSION = 384;

    private final EmbeddingModel embeddingModel;
    private final RagConfig ragConfig;
    private final QdrantConfig qdrantConfig;

    // Java 11+ HTTP client for Qdrant REST API (port 6333)
    private final HttpClient httpClient = HttpClient.newHttpClient();
    // Jackson for parsing Qdrant REST responses
    private final ObjectMapper objectMapper = new ObjectMapper();

    // LangChain4j embedding store — used only for addAll() (ingest path)
    // Non-final so clear() can rebuild it after recreating the collection
    private QdrantEmbeddingStore embeddingStore;

    public QdrantVectorStoreService(EmbeddingModel embeddingModel,
                                     RagConfig ragConfig,
                                     QdrantConfig qdrantConfig) {
        this.embeddingModel = embeddingModel;
        this.ragConfig = ragConfig;
        this.qdrantConfig = qdrantConfig;
    }

    @PostConstruct
    public void init() {
        String restBase = restBase();
        log.info("[RAG] Connecting to Qdrant at {}", restBase);
        try {
            ensureCollectionExists(restBase);
            embeddingStore = buildEmbeddingStore();
            log.info("[RAG] Qdrant store ready. Collection: '{}' (gRPC port {})",
                    qdrantConfig.getCollectionName(), qdrantConfig.getPort());
        } catch (Exception e) {
            throw new RuntimeException(
                    "[RAG] Cannot connect to Qdrant at " + restBase + ". " +
                    "Make sure Docker is running: docker-compose up -d qdrant", e);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // INGEST
    // ─────────────────────────────────────────────────────────────

    @Override
    public DocumentIngestResponse ingest(IngestRequest request) {
        // Upsert: remove any existing chunks for this documentName before re-ingesting.
        // Qdrant filter-delete returns 200 even when 0 points match, so this is safe on first ingest.
        deleteDocument(request.documentName());

        log.info("[RAG] Ingesting into Qdrant document='{}' type='{}' ({} chars)",
                request.documentName(), request.documentType(), request.content().length());

        // Document-level metadata — stored in every chunk so Qdrant payload carries full context
        Metadata meta = new Metadata();
        meta.put("documentName", request.documentName());
        if (request.documentType() != null)  meta.put("documentType", request.documentType());
        if (request.fileName() != null)      meta.put("fileName", request.fileName());
        if (request.fileExtension() != null) meta.put("fileExtension", request.fileExtension());

        Document document = Document.from(request.content(), meta);

        List<TextSegment> segments = DocumentSplitters
                .recursive(ragConfig.getMaxChunkSize(), ragConfig.getMaxOverlap())
                .split(document);

        String createdAt = Instant.now().toString();
        for (int i = 0; i < segments.size(); i++) {
            segments.get(i).metadata().put("chunkIndex", String.valueOf(i));
            segments.get(i).metadata().put("createdAt", createdAt);
        }

        List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
        embeddingStore.addAll(embeddings, segments);

        log.info("[RAG] Stored document='{}' as {} chunks in Qdrant", request.documentName(), segments.size());
        return new DocumentIngestResponse(request.documentName(), segments.size(), "INGESTED");
    }

    // ─────────────────────────────────────────────────────────────
    // SEARCH
    // ─────────────────────────────────────────────────────────────

    @Override
    public RagSearchResponse search(String query, int maxResults) {
        log.info("[RAG] Searching Qdrant: query='{}' maxResults={}", query, maxResults);
        List<RagSearchResponse.Result> results = findRelevant(query, maxResults);
        log.info("[RAG] Qdrant search returned {} results", results.size());
        return new RagSearchResponse(query, results);
    }

    /**
     * Uses the Qdrant REST search API directly instead of QdrantEmbeddingStore.search().
     *
     * Reason: LangChain4j 0.35.0 tries to recompute cosine similarity locally after getting
     * results back from Qdrant. Qdrant does not return stored vectors in search responses by
     * default, so LangChain4j gets 0-dim vectors and throws:
     *   "Length of vector a (0) must be equal to length of vector b (384)"
     * The ingest path (embeddingStore.addAll) is unaffected.
     */
    @Override
    public List<RagSearchResponse.Result> findRelevant(String query, int maxResults) {
        Embedding queryEmbedding = embeddingModel.embed(query).content();
        try {
            return searchViaRest(queryEmbedding.vectorAsList(), maxResults);
        } catch (Exception e) {
            throw new RuntimeException("Qdrant search failed for query: " + query, e);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // LIST DOCUMENTS
    // ─────────────────────────────────────────────────────────────

    /**
     * Scrolls all points in the collection and groups them by documentName.
     *
     * Uses Qdrant REST: POST /collections/{name}/points/scroll
     * Paginates in batches of 100 until next_page_offset is null.
     */
    @Override
    public List<DocumentInfo> listDocuments() {
        // docName → DocumentInfo (chunk 0 metadata), chunk count
        Map<String, DocumentInfo> metaMap   = new LinkedHashMap<>();
        Map<String, Integer>      countMap  = new LinkedHashMap<>();

        try {
            String nextOffset = null;

            do {
                String offsetClause = nextOffset == null ? "" :
                        ", \"offset\": " + objectMapper.writeValueAsString(nextOffset);

                String body = """
                        {
                            "limit": 100,
                            "with_payload": true,
                            "with_vector": false%s
                        }
                        """.formatted(offsetClause);

                String url = restBase() + "/collections/" + qdrantConfig.getCollectionName() + "/points/scroll";
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();

                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() != 200) {
                    log.warn("[RAG] Scroll returned {}: {}", res.statusCode(), res.body());
                    break;
                }

                JsonNode root   = objectMapper.readTree(res.body());
                JsonNode points = root.at("/result/points");
                JsonNode nextNode = root.at("/result/next_page_offset");
                nextOffset = (nextNode.isNull() || nextNode.isMissingNode()) ? null : nextNode.asText(null);

                for (JsonNode point : points) {
                    String docName   = point.at("/payload/documentName").asText("unknown");
                    String docType   = point.at("/payload/documentType").asText("OTHER");
                    String fileName  = point.at("/payload/fileName").asText("");
                    String createdAt = point.at("/payload/createdAt").asText("");
                    int chunkIndex   = parseIntSafe(point.at("/payload/chunkIndex").asText("0"));

                    countMap.merge(docName, 1, Integer::sum);

                    // Store document-level info from chunk 0 (it has the freshest createdAt)
                    if (chunkIndex == 0 || !metaMap.containsKey(docName)) {
                        metaMap.put(docName, new DocumentInfo(docName, docType, fileName, 0, createdAt));
                    }
                }
            } while (nextOffset != null);

        } catch (Exception e) {
            log.error("[RAG] Failed to list documents: {}", e.getMessage());
        }

        // Merge chunk counts into the DocumentInfo records
        return metaMap.entrySet().stream()
                .map(e -> {
                    DocumentInfo d = e.getValue();
                    return new DocumentInfo(d.documentName(), d.documentType(), d.fileName(),
                            countMap.getOrDefault(e.getKey(), 0), d.createdAt());
                })
                .toList();
    }

    // ─────────────────────────────────────────────────────────────
    // DELETE DOCUMENT
    // ─────────────────────────────────────────────────────────────

    /**
     * Deletes all chunks where payload.documentName == documentName.
     *
     * Qdrant REST: POST /collections/{name}/points/delete with a filter.
     */
    @Override
    public void deleteDocument(String documentName) {
        log.debug("[RAG] Removing existing chunks for document='{}' (no-op if new)", documentName);
        try {
            String url  = restBase() + "/collections/" + qdrantConfig.getCollectionName() + "/points/delete";
            // objectMapper.writeValueAsString() properly escapes special chars in the name
            String escapedName = objectMapper.writeValueAsString(documentName);

            String body = """
                    {
                        "filter": {
                            "must": [
                                {
                                    "key": "documentName",
                                    "match": {"value": %s}
                                }
                            ]
                        }
                    }
                    """.formatted(escapedName);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new RuntimeException("Qdrant delete returned " + response.statusCode() + ": " + response.body());
            }
            log.debug("[RAG] Finished removing chunks for document='{}'", documentName);

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete document '" + documentName + "' from Qdrant", e);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // CLEAR & HEALTH
    // ─────────────────────────────────────────────────────────────

    @Override
    public void clear() {
        String restBase = restBase();
        String collectionName = qdrantConfig.getCollectionName();
        log.info("[RAG] Clearing Qdrant collection '{}'", collectionName);
        try {
            deleteCollection(restBase, collectionName);
            createCollection(restBase, collectionName);
            embeddingStore = buildEmbeddingStore();
            log.info("[RAG] Qdrant collection '{}' cleared and recreated", collectionName);
        } catch (Exception e) {
            throw new RuntimeException("Failed to clear Qdrant collection: " + collectionName, e);
        }
    }

    @Override
    public RagHealthResponse health() {
        String url = restBase() + "/collections/" + qdrantConfig.getCollectionName();
        try {
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                long pointsCount = root.at("/result/points_count").asLong(0);
                return new RagHealthResponse("qdrant", true, qdrantConfig.getCollectionName(), pointsCount);
            }
            return new RagHealthResponse("qdrant", false, qdrantConfig.getCollectionName(), 0);
        } catch (Exception e) {
            log.warn("[RAG] Qdrant health check failed: {}", e.getMessage());
            return new RagHealthResponse("qdrant", false, qdrantConfig.getCollectionName(), 0);
        }
    }

    // ─────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────

    private List<RagSearchResponse.Result> searchViaRest(List<Float> vector, int maxResults) throws Exception {
        String url = restBase() + "/collections/" + qdrantConfig.getCollectionName() + "/points/search";

        String vectorJson = vector.stream()
                .map(Object::toString)
                .collect(Collectors.joining(",", "[", "]"));

        String body = """
                {
                    "vector": %s,
                    "limit": %d,
                    "with_payload": true,
                    "with_vector": false
                }
                """.formatted(vectorJson, maxResults);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Qdrant search returned " + response.statusCode() + ": " + response.body());
        }
        return parseSearchResults(response.body());
    }

    private List<RagSearchResponse.Result> parseSearchResults(String json) throws Exception {
        JsonNode root = objectMapper.readTree(json);
        JsonNode hits = root.at("/result");

        List<RagSearchResponse.Result> list = new ArrayList<>();
        for (JsonNode hit : hits) {
            double score   = hit.at("/score").asDouble();
            String text    = hit.at("/payload/text_segment").asText("");
            String docName = hit.at("/payload/documentName").asText("unknown");
            int chunkIndex = parseIntSafe(hit.at("/payload/chunkIndex").asText("0"));

            log.debug("[RAG] Hit: doc='{}' chunk={} score={} textLen={}",
                    docName, chunkIndex, Math.round(score * 1000.0) / 1000.0, text.length());

            list.add(new RagSearchResponse.Result(
                    docName,
                    chunkIndex,
                    Math.round(score * 1000.0) / 1000.0,
                    text
            ));
        }

        if (list.isEmpty()) {
            log.info("[RAG] Qdrant returned 0 hits");
        } else {
            log.info("[RAG] Qdrant returned {} hit(s). Scores: {}", list.size(),
                    list.stream().map(r -> String.valueOf(r.score())).toList());
        }
        return list;
    }

    private String restBase() {
        return "http://" + qdrantConfig.getHost() + ":" + qdrantConfig.getRestPort();
    }

    private QdrantEmbeddingStore buildEmbeddingStore() {
        return QdrantEmbeddingStore.builder()
                .host(qdrantConfig.getHost())
                .port(qdrantConfig.getPort())
                .collectionName(qdrantConfig.getCollectionName())
                .build();
    }

    private void ensureCollectionExists(String restBase) throws Exception {
        String url = restBase + "/collections/" + qdrantConfig.getCollectionName();
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200) {
            log.info("[RAG] Qdrant collection '{}' already exists", qdrantConfig.getCollectionName());
        } else if (response.statusCode() == 404) {
            log.info("[RAG] Collection '{}' not found — creating it", qdrantConfig.getCollectionName());
            createCollection(restBase, qdrantConfig.getCollectionName());
        } else {
            throw new RuntimeException(
                    "Unexpected status " + response.statusCode() + " when checking collection: " + response.body());
        }
    }

    private void createCollection(String restBase, String collectionName) throws Exception {
        String url = restBase + "/collections/" + collectionName;
        String body = """
                {
                    "vectors": {
                        "size": %d,
                        "distance": "Cosine"
                    }
                }
                """.formatted(EMBEDDING_DIMENSION);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException(
                    "Failed to create Qdrant collection '" + collectionName + "': " + response.body());
        }
        log.info("[RAG] Created Qdrant collection '{}' ({}-dim Cosine)", collectionName, EMBEDDING_DIMENSION);
    }

    private void deleteCollection(String restBase, String collectionName) throws Exception {
        String url = restBase + "/collections/" + collectionName;
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).DELETE().build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new RuntimeException(
                    "Failed to delete Qdrant collection '" + collectionName + "': " + response.body());
        }
        log.info("[RAG] Deleted Qdrant collection '{}'", collectionName);
    }

    private int parseIntSafe(String s) {
        if (s == null) return 0;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }
}
