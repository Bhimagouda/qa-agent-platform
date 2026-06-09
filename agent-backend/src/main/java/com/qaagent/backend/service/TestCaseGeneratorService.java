package com.qaagent.backend.service;

import com.qaagent.backend.ai.client.AiClientRouter;
import com.qaagent.backend.ai.parser.AiResponseParser;
import com.qaagent.backend.ai.prompt.TestCasePromptBuilder;
import com.qaagent.backend.ai.validator.AiJsonValidator;
import com.qaagent.backend.config.AiConfig;
import com.qaagent.backend.dto.GenerateTestCasesRequest;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.dto.TestCase;
import com.qaagent.backend.rag.service.RagContextService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Orchestrates test-case generation.
 *
 * When ai.mock-mode=true  → returns built-in test cases (no API call).
 * When ai.mock-mode=false → delegates to AiClientRouter which tries the primary
 *                           provider and falls back to the secondary on rate-limit or timeout.
 */
@Service
public class TestCaseGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(TestCaseGeneratorService.class);

    private static final Set<String> STOP_WORDS = Set.of(
            "should", "must", "can", "the", "a", "an", "using",
            "with", "by", "for", "in", "on", "is", "be", "to", "and",
            "give", "me", "get", "test", "cases", "flow", "generate", "please"
    );

    private final AiConfig aiConfig;
    private final AiClientRouter aiClientRouter;
    private final TestCasePromptBuilder promptBuilder;
    private final AiResponseParser responseParser;
    private final AiJsonValidator jsonValidator;
    private final RagContextService ragContextService;

    public TestCaseGeneratorService(AiConfig aiConfig,
                                    AiClientRouter aiClientRouter,
                                    TestCasePromptBuilder promptBuilder,
                                    AiResponseParser responseParser,
                                    AiJsonValidator jsonValidator,
                                    RagContextService ragContextService) {
        this.aiConfig           = aiConfig;
        this.aiClientRouter     = aiClientRouter;
        this.promptBuilder      = promptBuilder;
        this.responseParser     = responseParser;
        this.jsonValidator      = jsonValidator;
        this.ragContextService  = ragContextService;
    }

    public GenerateTestCasesResponse generate(GenerateTestCasesRequest request) {
        return generate(request, true);
    }

    public GenerateTestCasesResponse generate(GenerateTestCasesRequest request, boolean useRag) {
        if (aiConfig.isMockMode()) {
            log.info("[AI] mock-mode=true | Returning built-in test cases (no API call)");
            String feature = extractFeature(request.requirement());
            return new GenerateTestCasesResponse(feature, mockTestCases(feature, request.requirement()));
        }

        log.info("[AI] Generating test cases | primary={} useRag={}", aiConfig.getTestCaseProvider(), useRag);

        String ragContext = "";
        if (useRag) {
            ragContext = ragContextService.buildContext(request.requirement());
            if (!ragContext.isBlank()) {
                log.info("[RAG] Context injected into prompt ({} chars)", ragContext.length());
            }
        }

        String prompt   = promptBuilder.build(request.requirement(), ragContext);
        String rawText  = aiClientRouter.generate(prompt);
        GenerateTestCasesResponse response = responseParser.parse(rawText, aiConfig.getTestCaseProvider());
        jsonValidator.validate(response, aiConfig.getTestCaseProvider());
        log.info("[AI] Completed — {} test cases returned", response.testCases().size());
        return response;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Mock fallback (used when ai.mock-mode=true)
    // ──────────────────────────────────────────────────────────────────────────

    private List<TestCase> mockTestCases(String feature, String requirement) {
        return List.of(
                tc("Successful " + feature + " with valid inputs",
                        "High", "positive",
                        buildStepsFromRequirement(requirement),
                        "HTTP 200 — operation succeeds and a success payload is returned",
                        true),

                tc(feature + " fails with an invalid or malformed field value",
                        "High", "negative",
                        List.of("Send request with a field value that violates format rules",
                                "Observe the response"),
                        "HTTP 422 — validation error message identifies the invalid field",
                        true),

                tc(feature + " fails when required fields are missing",
                        "High", "negative",
                        List.of("Send request with an empty body or omit a required field",
                                "Observe the response"),
                        "HTTP 422 — error response lists the missing field(s)",
                        true),

                tc(feature + " fails when the caller is not authenticated",
                        "High", "security",
                        List.of("Send request without an Authorization header",
                                "Observe the response"),
                        "HTTP 401 — Unauthorized; no data is returned",
                        true),

                tc(feature + " fails when the caller lacks the required permission",
                        "Medium", "security",
                        List.of("Authenticate as a user who lacks the required role",
                                "Send the request",
                                "Observe the response"),
                        "HTTP 403 — Forbidden; access is denied",
                        true),

                tc(feature + " with exact minimum boundary value",
                        "Medium", "boundary",
                        List.of("Determine the minimum allowed value for the key numeric field",
                                "Send request with that exact value",
                                "Verify the response"),
                        "HTTP 200 — minimum value accepted and processed correctly",
                        true),

                tc(feature + " with exact maximum boundary value",
                        "Medium", "boundary",
                        List.of("Determine the maximum allowed value for the key numeric field",
                                "Send request with that exact value",
                                "Verify the response"),
                        "HTTP 200 — maximum value accepted and processed correctly",
                        true),

                tc(feature + " with a zero-amount value",
                        "Medium", "edge",
                        List.of("Send request with amount or quantity set to 0",
                                "Observe the response"),
                        "HTTP 422 or 400 — zero value is rejected with a clear error message",
                        true),

                tc(feature + " with a duplicate / concurrent request",
                        "High", "edge",
                        List.of("Send the same valid request twice in rapid succession",
                                "Observe both responses"),
                        "System handles duplicate gracefully: second request returns HTTP 409 or is idempotent",
                        true),

                tc(feature + " field-level validation: value exceeds maximum length",
                        "Low", "validation",
                        List.of("Identify a text field with a documented maximum length",
                                "Send request with a value one character longer than the maximum",
                                "Observe the response"),
                        "HTTP 422 — error indicates the field value is too long",
                        true),

                tc(feature + " fails when upstream service is unavailable",
                        "High", "edge",
                        List.of("Simulate a downstream service timeout or 5xx error",
                                "Send a valid request",
                                "Observe the system response"),
                        "HTTP 503 or 502 — error is surfaced gracefully; no data corruption occurs",
                        false),

                tc(feature + " with special characters in a free-text field",
                        "Low", "validation",
                        List.of("Send request with special characters (e.g. <script>, ' OR 1=1, null bytes) in a text field",
                                "Observe the response"),
                        "HTTP 422 or 400 — input is rejected or sanitised; no server error; no injection succeeds",
                        true)
        );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────────────────────────────────

    private TestCase tc(String title, String priority, String type,
                        List<String> steps, String expectedResult,
                        boolean automationCandidate) {
        return new TestCase(title, priority, type, steps, expectedResult, automationCandidate);
    }

    private String extractFeature(String requirement) {
        String[] words = requirement.split("\\s+");
        return Arrays.stream(words)
                .filter(w -> !STOP_WORDS.contains(w.toLowerCase()))
                .limit(3)
                .map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private List<String> buildStepsFromRequirement(String requirement) {
        String[] parts = requirement.split("(?i)\\s+(using|and|with|then|after)\\s+");
        return Arrays.stream(parts)
                .map(String::trim)
                .filter(p -> !p.isEmpty())
                .collect(Collectors.toList());
    }
}
