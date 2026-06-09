package com.qaagent.backend.rag.controller;

import com.qaagent.backend.rag.dto.DocumentIngestResponse;
import com.qaagent.backend.rag.dto.DocumentListResponse;
import com.qaagent.backend.rag.dto.DocumentUploadRequest;
import com.qaagent.backend.rag.dto.RagHealthResponse;
import com.qaagent.backend.rag.dto.RagSearchRequest;
import com.qaagent.backend.rag.dto.RagSearchResponse;
import com.qaagent.backend.rag.service.DocumentIngestionService;
import com.qaagent.backend.rag.service.RagSearchService;
import com.qaagent.backend.rag.vector.VectorStoreService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * REST API for RAG document management.
 *
 * POST   /api/rag/ingest-text              — ingest a text document
 * POST   /api/rag/ingest-file              — ingest an uploaded file (.txt .md .json .yaml .yml .pdf)
 * POST   /api/rag/search                   — search for relevant chunks by query
 * GET    /api/rag/documents                — list all ingested documents
 * DELETE /api/rag/documents/{documentName} — delete all chunks for one document
 * GET    /api/rag/health                   — store health and chunk count
 * DELETE /api/rag/clear                    — remove all stored vectors
 */
@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final DocumentIngestionService ingestionService;
    private final RagSearchService searchService;
    private final VectorStoreService vectorStoreService;

    public RagController(DocumentIngestionService ingestionService,
                         RagSearchService searchService,
                         VectorStoreService vectorStoreService) {
        this.ingestionService   = ingestionService;
        this.searchService      = searchService;
        this.vectorStoreService = vectorStoreService;
    }

    @PostMapping("/ingest-text")
    public ResponseEntity<DocumentIngestResponse> ingestText(
            @Valid @RequestBody DocumentUploadRequest request) {
        return ResponseEntity.ok(ingestionService.ingest(request));
    }

    @PostMapping(value = "/ingest-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentIngestResponse> ingestFile(
            @RequestPart("file") MultipartFile file,
            @RequestPart("documentName") String documentName,
            @RequestPart(value = "documentType", required = false) String documentType)
            throws IOException {
        return ResponseEntity.ok(ingestionService.ingestFile(file, documentName, documentType));
    }

    @PostMapping("/search")
    public ResponseEntity<RagSearchResponse> search(
            @Valid @RequestBody RagSearchRequest request) {
        return ResponseEntity.ok(searchService.search(request));
    }

    @GetMapping("/documents")
    public ResponseEntity<DocumentListResponse> listDocuments() {
        return ResponseEntity.ok(new DocumentListResponse(vectorStoreService.listDocuments()));
    }

    @DeleteMapping("/documents/{documentName}")
    public ResponseEntity<Void> deleteDocument(@PathVariable String documentName) {
        vectorStoreService.deleteDocument(documentName);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/health")
    public ResponseEntity<RagHealthResponse> health() {
        return ResponseEntity.ok(vectorStoreService.health());
    }

    @DeleteMapping("/clear")
    public ResponseEntity<Void> clear() {
        vectorStoreService.clear();
        return ResponseEntity.noContent().build();
    }
}
