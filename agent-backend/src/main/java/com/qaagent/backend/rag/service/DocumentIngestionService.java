package com.qaagent.backend.rag.service;

import com.qaagent.backend.exception.AgentException;
import com.qaagent.backend.rag.dto.DocumentIngestResponse;
import com.qaagent.backend.rag.dto.DocumentUploadRequest;
import com.qaagent.backend.rag.dto.IngestRequest;
import com.qaagent.backend.rag.parser.DocumentParser;
import com.qaagent.backend.rag.parser.DocumentParserFactory;
import com.qaagent.backend.rag.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Service
public class DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionService.class);

    private final VectorStoreService vectorStoreService;
    private final DocumentParserFactory parserFactory;

    public DocumentIngestionService(VectorStoreService vectorStoreService,
                                    DocumentParserFactory parserFactory) {
        this.vectorStoreService = vectorStoreService;
        this.parserFactory = parserFactory;
    }

    /** Ingests a plain-text request body (POST /api/rag/ingest-text). */
    public DocumentIngestResponse ingest(DocumentUploadRequest request) {
        String docType = (request.documentType() != null && !request.documentType().isBlank())
                ? request.documentType() : "OTHER";
        return vectorStoreService.ingest(
                new IngestRequest(request.documentName(), request.content(), docType, null, null));
    }

    /**
     * Parses and ingests an uploaded file (POST /api/rag/ingest-file).
     *
     * @param file         multipart file (.txt, .md, .json, .yaml, .yml, .pdf)
     * @param documentName unique key for this document in the vector store
     * @param documentType optional tag — API_SPEC | REQUIREMENT | TEST_CASE |
     *                     FRAMEWORK_DOC | BUG_HISTORY | OTHER (defaults to OTHER)
     */
    public DocumentIngestResponse ingestFile(MultipartFile file,
                                             String documentName,
                                             String documentType) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new AgentException("Uploaded file is empty");
        }
        if (documentName == null || documentName.isBlank()) {
            throw new AgentException("documentName must not be blank");
        }

        String originalFilename = file.getOriginalFilename() != null
                ? file.getOriginalFilename() : "";

        log.info("[RAG] Parsing uploaded file='{}' size={} bytes",
                originalFilename, file.getSize());

        DocumentParser parser = parserFactory.getParser(originalFilename);
        String content = parser.parse(file);

        String fileExtension = extractExtension(originalFilename);
        String resolvedType = (documentType != null && !documentType.isBlank())
                ? documentType : "OTHER";

        return vectorStoreService.ingest(
                new IngestRequest(documentName, content, resolvedType, originalFilename, fileExtension));
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot + 1).toLowerCase() : "";
    }
}
