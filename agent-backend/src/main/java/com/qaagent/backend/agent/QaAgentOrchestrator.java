package com.qaagent.backend.agent;

import com.qaagent.backend.dto.GenerateAutomationCodeRequest;
import com.qaagent.backend.dto.GenerateAutomationCodeResponse;
import com.qaagent.backend.dto.GenerateTestCasesRequest;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.dto.RunTestsResponse;
import com.qaagent.backend.dto.WriteTestRequest;
import com.qaagent.backend.exception.AgentException;
import com.qaagent.backend.rag.service.RagContextService;
import com.qaagent.backend.service.AutomationCodeGeneratorService;
import com.qaagent.backend.service.FrameworkService;
import com.qaagent.backend.service.TestCaseGeneratorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * QA Agent orchestrator.
 *
 * Coordinates existing services into a single, trackable pipeline run.
 * Each action is executed in canonical order, with full step-level visibility
 * (status, timing, summary, error) returned in the response.
 *
 * ── How this differs from calling the individual /api/agent/* endpoints ──
 *
 *   Individual endpoints (e.g. /api/agent/test-cases/generate) do one thing:
 *   you call them separately, wire the outputs yourself, and get no pipeline-level
 *   visibility.
 *
 *   POST /api/agent/run gives you:
 *     1. A single call that runs the full requested pipeline
 *     2. State threading — each step's output is automatically fed to the next
 *        (e.g. test cases from step 2 are passed directly into step 3)
 *     3. Step tracking — name, status, timing, summary, and error per step
 *     4. Prerequisite validation — the orchestrator rejects impossible sequences
 *        (e.g. WRITE_TO_FRAMEWORK without GENERATE_AUTOMATION_CODE)
 *     5. Graceful degradation — if one step fails, downstream steps are skipped
 *        and the partial result is still returned with a nextSuggestedAction hint
 *
 *   The underlying business logic is NOT duplicated here — this class delegates
 *   entirely to the existing service layer.
 *
 * ── LangChain4j role ──
 *   LangChain4j provides the RAG infrastructure used by RagContextService
 *   (vector store, embedding model, document splitters). The orchestrator
 *   leverages this for the RAG_SEARCH step. Future iterations could use
 *   LangChain4j AI Services or a tools-based agent for fully autonomous planning.
 */
@Service
public class QaAgentOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(QaAgentOrchestrator.class);

    // Canonical step order — actions are always executed in this sequence
    // regardless of how the client orders them in the request
    private static final List<String> CANONICAL_ORDER = List.of(
            "GENERATE_TEST_CASES",
            "GENERATE_AUTOMATION_CODE",
            "WRITE_TO_FRAMEWORK",
            "RUN_TESTS"
    );

    private final RagContextService ragContextService;
    private final TestCaseGeneratorService testCaseGeneratorService;
    private final AutomationCodeGeneratorService automationCodeGeneratorService;
    private final FrameworkService frameworkService;

    public QaAgentOrchestrator(RagContextService ragContextService,
                                TestCaseGeneratorService testCaseGeneratorService,
                                AutomationCodeGeneratorService automationCodeGeneratorService,
                                FrameworkService frameworkService) {
        this.ragContextService              = ragContextService;
        this.testCaseGeneratorService       = testCaseGeneratorService;
        this.automationCodeGeneratorService = automationCodeGeneratorService;
        this.frameworkService               = frameworkService;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PUBLIC API
    // ─────────────────────────────────────────────────────────────────────────

    public QaAgentResult run(QaAgentRunRequest request) {
        Set<String> actions = resolveActions(request);
        validateActionSequence(actions);

        log.info("[Agent] Starting pipeline for requirement='{}' actions={} useRag={}",
                request.requirement(), actions, request.useRag());

        QaAgentState state = new QaAgentState(request.requirement());
        List<QaAgentStep> steps = new ArrayList<>();

        // RAG_SEARCH is not in the canonical actions list (it always runs when useRag=true,
        // independent of what the client put in actions)
        if (request.useRag()) {
            runRagSearch(state, steps);
        }

        // canContinue is false after a step failure — downstream steps are SKIPPED
        boolean canContinue = true;

        // ── GENERATE_TEST_CASES ──────────────────────────────────────────────
        if (actions.contains("GENERATE_TEST_CASES")) {
            QaAgentStep step = new QaAgentStep("GENERATE_TEST_CASES");
            steps.add(step);

            if (!canContinue) {
                step.markSkipped("Skipped — a preceding step failed.");
            } else {
                step.markInProgress();
                try {
                    GenerateTestCasesResponse result = testCaseGeneratorService.generate(
                            new GenerateTestCasesRequest(state.getRequirement()), request.useRag());
                    state.setGeneratedTestCases(result);
                    step.markCompleted(String.format(
                            "Generated %d test cases for feature '%s'",
                            result.testCases().size(), result.feature()));
                    log.info("[Agent] GENERATE_TEST_CASES: {} test cases", result.testCases().size());
                } catch (Exception e) {
                    step.markFailed(e.getMessage());
                    state.addError("GENERATE_TEST_CASES: " + e.getMessage());
                    canContinue = false;
                    log.error("[Agent] GENERATE_TEST_CASES failed: {}", e.getMessage());
                }
            }
        }

        // ── GENERATE_AUTOMATION_CODE ─────────────────────────────────────────
        if (actions.contains("GENERATE_AUTOMATION_CODE")) {
            QaAgentStep step = new QaAgentStep("GENERATE_AUTOMATION_CODE");
            steps.add(step);

            if (!canContinue || state.getGeneratedTestCases() == null) {
                step.markSkipped("Skipped — GENERATE_TEST_CASES did not produce output.");
            } else {
                step.markInProgress();
                try {
                    GenerateTestCasesResponse tc = state.getGeneratedTestCases();
                    GenerateAutomationCodeResponse result = automationCodeGeneratorService.generate(
                            new GenerateAutomationCodeRequest(tc.feature(), tc.testCases()));
                    state.setGeneratedAutomationCode(result);
                    step.markCompleted(String.format(
                            "Generated class '%s' at '%s'",
                            result.className(), result.relativePath()));
                    log.info("[Agent] GENERATE_AUTOMATION_CODE: {}", result.className());
                } catch (Exception e) {
                    step.markFailed(e.getMessage());
                    state.addError("GENERATE_AUTOMATION_CODE: " + e.getMessage());
                    canContinue = false;
                    log.error("[Agent] GENERATE_AUTOMATION_CODE failed: {}", e.getMessage());
                }
            }
        }

        // ── WRITE_TO_FRAMEWORK ───────────────────────────────────────────────
        if (actions.contains("WRITE_TO_FRAMEWORK")) {
            QaAgentStep step = new QaAgentStep("WRITE_TO_FRAMEWORK");
            steps.add(step);

            if (!canContinue || state.getGeneratedAutomationCode() == null) {
                step.markSkipped("Skipped — GENERATE_AUTOMATION_CODE did not produce output.");
            } else {
                step.markInProgress();
                try {
                    GenerateAutomationCodeResponse code = state.getGeneratedAutomationCode();
                    frameworkService.writeTest(
                            new WriteTestRequest(code.className(), code.relativePath(), code.code()));
                    state.setWrittenFilePath(code.relativePath());
                    step.markCompleted("Written to " + code.relativePath());
                    log.info("[Agent] WRITE_TO_FRAMEWORK: {}", code.relativePath());
                } catch (Exception e) {
                    step.markFailed(e.getMessage());
                    state.addError("WRITE_TO_FRAMEWORK: " + e.getMessage());
                    canContinue = false;
                    log.error("[Agent] WRITE_TO_FRAMEWORK failed: {}", e.getMessage());
                }
            }
        }

        // ── RUN_TESTS ────────────────────────────────────────────────────────
        if (actions.contains("RUN_TESTS")) {
            QaAgentStep step = new QaAgentStep("RUN_TESTS");
            steps.add(step);

            if (!canContinue || state.getWrittenFilePath() == null) {
                step.markSkipped("Skipped — WRITE_TO_FRAMEWORK did not complete successfully.");
            } else {
                step.markInProgress();
                try {
                    RunTestsResponse result = frameworkService.runTests();
                    state.setExecutionResult(result);
                    // Maven test failures (exit code != 0) are a test result, not a pipeline error.
                    // The step is COMPLETED either way — the summary captures pass/fail.
                    step.markCompleted(String.format(
                            "Tests %s (exit code %d)", result.status(), result.exitCode()));
                    log.info("[Agent] RUN_TESTS: {} (exit {})", result.status(), result.exitCode());
                } catch (Exception e) {
                    step.markFailed(e.getMessage());
                    state.addError("RUN_TESTS: " + e.getMessage());
                    log.error("[Agent] RUN_TESTS failed: {}", e.getMessage());
                }
            }
        }

        QaAgentResult result = buildResult(state, steps, actions);
        log.info("[Agent] Pipeline finished — overall status: {}", result.status());
        return result;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Runs the optional RAG_SEARCH step.
     * A RAG failure is non-blocking — the pipeline continues without context.
     * (TestCaseGeneratorService will still attempt its own internal RAG call.)
     */
    private void runRagSearch(QaAgentState state, List<QaAgentStep> steps) {
        QaAgentStep step = new QaAgentStep("RAG_SEARCH");
        steps.add(step);
        step.markInProgress();
        try {
            String context = ragContextService.buildContext(state.getRequirement());
            state.setRagContext(context);
            if (context.isBlank()) {
                step.markCompleted("No relevant context found in the knowledge base.");
            } else {
                long chunkCount = context.lines()
                        .filter(l -> l.startsWith("--- Context")).count();
                step.markCompleted(String.format(
                        "Retrieved %d context chunk(s) (%d chars)", chunkCount, context.length()));
            }
        } catch (Exception e) {
            // Non-fatal: mark failed but let the pipeline continue
            step.markFailed(e.getMessage());
            state.addError("RAG_SEARCH: " + e.getMessage());
            log.warn("[Agent] RAG_SEARCH failed (pipeline will continue without context): {}", e.getMessage());
        }
    }

    /**
     * Merges the explicit actions list with the writeToFramework / runTests shortcut flags,
     * then returns them in canonical pipeline order.
     */
    private Set<String> resolveActions(QaAgentRunRequest request) {
        Set<String> raw = new LinkedHashSet<>();
        if (request.actions() != null) raw.addAll(request.actions());
        if (request.writeToFramework()) raw.add("WRITE_TO_FRAMEWORK");
        if (request.runTests())         raw.add("RUN_TESTS");

        // Preserve canonical order regardless of what the client sent
        Set<String> ordered = new LinkedHashSet<>();
        CANONICAL_ORDER.forEach(a -> { if (raw.contains(a)) ordered.add(a); });

        if (ordered.isEmpty()) {
            throw new AgentException("No valid actions specified. Supported: " + CANONICAL_ORDER);
        }
        return ordered;
    }

    /**
     * Enforces prerequisite rules:
     *   GENERATE_AUTOMATION_CODE requires GENERATE_TEST_CASES
     *   WRITE_TO_FRAMEWORK       requires GENERATE_AUTOMATION_CODE
     *   RUN_TESTS                requires WRITE_TO_FRAMEWORK
     *
     * This prevents silent no-ops (e.g. writing a file that was never generated).
     */
    private void validateActionSequence(Set<String> actions) {
        if (actions.contains("GENERATE_AUTOMATION_CODE") && !actions.contains("GENERATE_TEST_CASES")) {
            throw new AgentException(
                    "GENERATE_AUTOMATION_CODE requires GENERATE_TEST_CASES to also be in actions " +
                    "(automation code needs test cases as input).");
        }
        if (actions.contains("WRITE_TO_FRAMEWORK") && !actions.contains("GENERATE_AUTOMATION_CODE")) {
            throw new AgentException(
                    "WRITE_TO_FRAMEWORK requires GENERATE_AUTOMATION_CODE to also be in actions " +
                    "(there is no code to write without generating it first).");
        }
        if (actions.contains("RUN_TESTS") && !actions.contains("WRITE_TO_FRAMEWORK")) {
            throw new AgentException(
                    "RUN_TESTS requires WRITE_TO_FRAMEWORK to also be in actions " +
                    "(tests must be written to the framework before they can be run).");
        }
    }

    private QaAgentResult buildResult(QaAgentState state,
                                       List<QaAgentStep> steps,
                                       Set<String> actions) {
        return new QaAgentResult(
                determineStatus(steps),
                steps,
                state.getGeneratedTestCases(),
                state.getGeneratedAutomationCode(),
                state.getExecutionResult(),
                suggestNextAction(actions, steps)
        );
    }

    private String determineStatus(List<QaAgentStep> steps) {
        long failed    = steps.stream().filter(s -> "FAILED".equals(s.getStatus())).count();
        long completed = steps.stream().filter(s -> "COMPLETED".equals(s.getStatus())).count();
        if (failed == 0)    return "COMPLETED";
        if (completed == 0) return "FAILED";
        return "PARTIAL";
    }

    private String suggestNextAction(Set<String> executedActions, List<QaAgentStep> steps) {
        boolean anyFailed = steps.stream().anyMatch(s -> "FAILED".equals(s.getStatus()));
        if (anyFailed) {
            return "Review the errorMessage in the failed step, fix the issue, then retry.";
        }
        if (executedActions.contains("RUN_TESTS")) {
            return "Pipeline complete. Review the RUN_TESTS step summary for pass/fail details.";
        }
        if (executedActions.contains("WRITE_TO_FRAMEWORK")) {
            return "Run tests: POST /api/agent/run { actions:[...all above..., \"RUN_TESTS\"] } " +
                   "or call POST /api/agent/framework/run-tests directly.";
        }
        if (executedActions.contains("GENERATE_AUTOMATION_CODE")) {
            return "Write to framework: add \"WRITE_TO_FRAMEWORK\" to actions (or set writeToFramework: true).";
        }
        if (executedActions.contains("GENERATE_TEST_CASES")) {
            return "Generate automation code: add \"GENERATE_AUTOMATION_CODE\" to actions.";
        }
        return "Start with GENERATE_TEST_CASES in actions.";
    }
}
