package com.qaagent.backend.rag.vector;

import com.qaagent.backend.exception.AgentException;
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
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@ConditionalOnProperty(name = "rag.store-type", havingValue = "in-memory", matchIfMissing = true)
public class InMemoryVectorStoreService implements VectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(InMemoryVectorStoreService.class);

    private final EmbeddingModel embeddingModel;
    private final RagConfig ragConfig;

    private InMemoryEmbeddingStore<TextSegment> store;

    // Tracks all (embedding, segment) pairs so we can rebuild the store on delete.
    // InMemoryEmbeddingStore has no per-entry delete API, so rebuild is the only option.
    private final List<EmbeddingWithSegment> allEntries = new ArrayList<>();

    // Tracks chunk count for health() and document metadata for listDocuments()
    private int totalChunks = 0;
    private final Map<String, DocumentInfo> documentRegistry = new LinkedHashMap<>();

    public InMemoryVectorStoreService(EmbeddingModel embeddingModel, RagConfig ragConfig) {
        this.embeddingModel = embeddingModel;
        this.ragConfig = ragConfig;
        this.store = new InMemoryEmbeddingStore<>();
        log.info("[RAG] Using IN-MEMORY vector store (data will be lost on restart)");
    }

    @Override
    public DocumentIngestResponse ingest(IngestRequest request) {
        // Upsert: if this documentName already exists, replace it
        if (documentRegistry.containsKey(request.documentName())) {
            int oldChunks = documentRegistry.get(request.documentName()).chunks();
            removeDocumentEntries(request.documentName());
            documentRegistry.remove(request.documentName());
            totalChunks -= oldChunks;
            rebuildStore();
            log.info("[RAG] Replacing existing document='{}' ({} old chunks removed)", request.documentName(), oldChunks);
        }

        log.info("[RAG] Ingesting document='{}' type='{}' ({} chars)",
                request.documentName(), request.documentType(), request.content().length());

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
        store.addAll(embeddings, segments);

        // Track entries for future delete/rebuild
        for (int i = 0; i < segments.size(); i++) {
            allEntries.add(new EmbeddingWithSegment(embeddings.get(i), segments.get(i)));
        }
        totalChunks += segments.size();

        documentRegistry.put(request.documentName(), new DocumentInfo(
                request.documentName(),
                request.documentType() != null ? request.documentType() : "OTHER",
                request.fileName() != null ? request.fileName() : "",
                segments.size(),
                createdAt
        ));

        log.info("[RAG] Stored document='{}' as {} chunks (total: {})",
                request.documentName(), segments.size(), totalChunks);
        return new DocumentIngestResponse(request.documentName(), segments.size(), "INGESTED");
    }

    @Override
    public RagSearchResponse search(String query, int maxResults) {
        log.info("[RAG] Searching: query='{}' maxResults={}", query, maxResults);
        List<RagSearchResponse.Result> results = findRelevant(query, maxResults);
        log.info("[RAG] Search returned {} results", results.size());
        return new RagSearchResponse(query, results);
    }

    @Override
    public List<RagSearchResponse.Result> findRelevant(String query, int maxResults) {
        Embedding queryEmbedding = embeddingModel.embed(query).content();
        List<EmbeddingMatch<TextSegment>> matches = store.search(
                EmbeddingSearchRequest.builder()
                        .queryEmbedding(queryEmbedding)
                        .maxResults(maxResults)
                        .build()
        ).matches();
        return matches.stream().map(this::toResult).toList();
    }

    @Override
    public List<DocumentInfo> listDocuments() {
        return new ArrayList<>(documentRegistry.values());
    }

    @Override
    public void deleteDocument(String documentName) {
        if (!documentRegistry.containsKey(documentName)) {
            throw new AgentException("Document '" + documentName + "' not found in the knowledge base.");
        }
        int removed = documentRegistry.get(documentName).chunks();
        removeDocumentEntries(documentName);
        documentRegistry.remove(documentName);
        totalChunks -= removed;
        rebuildStore();
        log.info("[RAG] Deleted document='{}' ({} chunks removed, total now: {})",
                documentName, removed, totalChunks);
    }

    @Override
    public void clear() {
        store = new InMemoryEmbeddingStore<>();
        totalChunks = 0;
        documentRegistry.clear();
        allEntries.clear();
        log.info("[RAG] In-memory store cleared");
    }

    @Override
    public RagHealthResponse health() {
        return new RagHealthResponse("in-memory", true, "in-memory", totalChunks);
    }

    // ── private helpers ──────────────────────────────────────────────

    private void removeDocumentEntries(String documentName) {
        allEntries.removeIf(e ->
                documentName.equals(e.segment().metadata().getString("documentName")));
    }

    // Replaces the store with a fresh instance containing only allEntries.
    // Called after delete to remove stale vectors; O(n) but acceptable for dev/small corpora.
    private void rebuildStore() {
        store = new InMemoryEmbeddingStore<>();
        if (!allEntries.isEmpty()) {
            store.addAll(
                    allEntries.stream().map(EmbeddingWithSegment::embedding).toList(),
                    allEntries.stream().map(EmbeddingWithSegment::segment).toList()
            );
        }
    }

    private RagSearchResponse.Result toResult(EmbeddingMatch<TextSegment> match) {
        TextSegment segment = match.embedded();
        String documentName = segment.metadata().getString("documentName");
        String chunkIndexStr = segment.metadata().getString("chunkIndex");
        return new RagSearchResponse.Result(
                documentName != null ? documentName : "unknown",
                parseIntSafe(chunkIndexStr),
                Math.round(match.score() * 1000.0) / 1000.0,
                segment.text()
        );
    }

    private int parseIntSafe(String s) {
        if (s == null) return 0;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    private record EmbeddingWithSegment(Embedding embedding, TextSegment segment) {}
}
