package com.qaagent.backend.n8n.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qaagent.backend.agent.QaAgentOrchestrator;
import com.qaagent.backend.agent.QaAgentResult;
import com.qaagent.backend.agent.QaAgentRunRequest;
import com.qaagent.backend.n8n.dto.N8nAgentRequest;
import com.qaagent.backend.n8n.dto.N8nAgentResponse;
import com.qaagent.backend.n8n.mapper.N8nResponseMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the n8n-facing QA Agent pipeline.
 *
 * Responsibilities:
 *   1. Validate the incoming N8nAgentRequest and return n8n-friendly errors
 *   2. Convert boolean flags to the canonical actions list
 *   3. Delegate to QaAgentOrchestrator (no business logic duplicated here)
 *   4. Map the result to N8nAgentResponse via N8nResponseMapper
 *   5. Fire an optional HTTP callback if callbackUrl is provided
 */
@Service
public class N8nAgentService {

    private static final Logger log = LoggerFactory.getLogger(N8nAgentService.class);

    private final QaAgentOrchestrator orchestrator;
    private final N8nResponseMapper   mapper;
    private final ObjectMapper        objectMapper;
    private final HttpClient          httpClient;

    public N8nAgentService(QaAgentOrchestrator orchestrator,
                            N8nResponseMapper mapper,
                            ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.mapper       = mapper;
        this.objectMapper = objectMapper;
        this.httpClient   = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public N8nAgentResponse run(N8nAgentRequest request) {
        String workflowId = UUID.randomUUID().toString();

        // ── Validate ─────────────────────────────────────────────────────────
        String validationError = validate(request);
        if (validationError != null) {
            log.warn("[N8n] Validation failed for workflowId={}: {}", workflowId, validationError);
            return mapper.toValidationError(workflowId, request.requirement(), validationError);
        }

        // ── Build and run pipeline ───────────────────────────────────────────
        log.info("[N8n] Starting pipeline workflowId={} requirement='{}'",
                workflowId, request.requirement());

        QaAgentRunRequest agentRequest = new QaAgentRunRequest(
                request.requirement(),
                buildActions(request),
                request.useRag(),
                false,
                false
        );

        QaAgentResult agentResult = orchestrator.run(agentRequest);

        // ── Map result ───────────────────────────────────────────────────────
        N8nAgentResponse response = mapper.toResponse(workflowId, agentResult, request);

        log.info("[N8n] Pipeline finished workflowId={} status={}", workflowId, response.status());

        // ── Optional callback ─────────────────────────────────────────────────
        if (request.callbackUrl() != null && !request.callbackUrl().isBlank()) {
            sendCallback(request.callbackUrl(), response);
        }

        return response;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRIVATE
    // ─────────────────────────────────────────────────────────────────────────

    private String validate(N8nAgentRequest request) {
        if (request.requirement() == null || request.requirement().isBlank()) {
            return "requirement must not be blank";
        }
        boolean noActions = !request.generateTestCases()
                && !request.generateAutomationCode()
                && !request.writeToFramework()
                && !request.runTests();
        if (noActions) {
            return "At least one action must be selected " +
                   "(generateTestCases, generateAutomationCode, writeToFramework, or runTests).";
        }
        if (request.runTests() && !request.writeToFramework()) {
            return "runTests requires writeToFramework to also be true " +
                   "(tests must be written to the framework before they can be run).";
        }
        return null;
    }

    private List<String> buildActions(N8nAgentRequest request) {
        List<String> actions = new ArrayList<>();
        if (request.generateTestCases())      actions.add("GENERATE_TEST_CASES");
        if (request.generateAutomationCode()) actions.add("GENERATE_AUTOMATION_CODE");
        if (request.writeToFramework())       actions.add("WRITE_TO_FRAMEWORK");
        if (request.runTests())               actions.add("RUN_TESTS");
        return actions;
    }

    private void sendCallback(String callbackUrl, N8nAgentResponse response) {
        try {
            String json = objectMapper.writeValueAsString(response);
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(callbackUrl))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofSeconds(10))
                    .build();
            HttpResponse<String> httpResponse = httpClient.send(
                    httpRequest, HttpResponse.BodyHandlers.ofString());
            log.info("[N8n] Callback to {} returned HTTP {}", callbackUrl, httpResponse.statusCode());
        } catch (Exception e) {
            log.warn("[N8n] Callback to {} failed (non-fatal): {}", callbackUrl, e.getMessage());
        }
    }
}
