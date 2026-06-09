package com.qaagent.backend.rag.service;

import com.qaagent.backend.rag.config.RagConfig;
import com.qaagent.backend.rag.dto.RagSearchResponse;
import com.qaagent.backend.rag.vector.VectorStoreService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Builds a plain-text context block from the vector store for a given requirement.
 *
 * Called by TestCaseGeneratorService before building the AI prompt.
 * The context is injected into the prompt so the AI generates test cases that
 * reference real API details from the project's documentation.
 *
 * Returns an empty string when:
 *   - rag.enabled = false
 *   - No documents have been ingested yet
 *   - No chunks score above the minimum relevance threshold (0.5)
 */
@Service
public class RagContextService {

    private static final Logger log = LoggerFactory.getLogger(RagContextService.class);

    private final VectorStoreService vectorStoreService;
    private final RagConfig ragConfig;

    public RagContextService(VectorStoreService vectorStoreService, RagConfig ragConfig) {
        this.vectorStoreService = vectorStoreService;
        this.ragConfig          = ragConfig;
    }

    /**
     * Finds the most relevant document chunks for the requirement and formats
     * them as a readable context string for the AI prompt.
     *
     * @param requirement the business requirement from the user
     * @return formatted context string, or empty string if RAG is disabled / no results
     */
    public String buildContext(String requirement) {
        if (!ragConfig.isEnabled()) {
            log.debug("[RAG] RAG is disabled — skipping context retrieval");
            return "";
        }

        List<RagSearchResponse.Result> results =
                vectorStoreService.findRelevant(requirement, ragConfig.getMaxResults());

        if (results.isEmpty()) {
            log.info("[RAG] Search returned 0 results — Qdrant collection may be empty. " +
                     "Check: curl http://localhost:8080/api/rag/health");
            return "";
        }

        double minScore = ragConfig.getMinScore();

        List<RagSearchResponse.Result> relevant = results.stream()
                .filter(r -> r.score() >= minScore)
                .toList();

        if (relevant.isEmpty()) {
            double topScore = results.stream().mapToDouble(RagSearchResponse.Result::score).max().orElse(0);
            log.info("[RAG] {} result(s) returned but all scored below min-score={}. Top score={}. " +
                     "Lower rag.min-score in application.yml if this content is relevant.",
                    results.size(), minScore, topScore);
            return "";
        }

        log.info("[RAG] Found {} relevant chunks for context", relevant.size());
        return formatContext(relevant);
    }

    private String formatContext(List<RagSearchResponse.Result> results) {
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < results.size(); i++) {
            RagSearchResponse.Result result = results.get(i);
            sb.append("--- Context ").append(i + 1);
            sb.append(" (source: ").append(result.documentName()).append(")");
            sb.append(" ---\n");
            sb.append(result.content().trim());
            sb.append("\n\n");
        }

        return sb.toString().trim();
    }
}
