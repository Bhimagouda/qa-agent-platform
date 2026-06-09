package com.qaagent.backend.n8n.mapper;

import com.qaagent.backend.agent.QaAgentResult;
import com.qaagent.backend.agent.QaAgentStep;
import com.qaagent.backend.dto.RunTestsResponse;
import com.qaagent.backend.n8n.dto.N8nAgentRequest;
import com.qaagent.backend.n8n.dto.N8nAgentResponse;
import com.qaagent.backend.n8n.dto.N8nErrorResponse;
import com.qaagent.backend.n8n.dto.N8nStepResult;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Converts QaAgentResult into the flattened N8nAgentResponse format.
 *
 * Responsibilities:
 *   - Flatten nested testCases / automationCode / executionResult into scalar fields
 *   - Convert QaAgentStep timings into durationMs
 *   - Build a human-readable summary string
 *   - Build validation-error responses in the same shape
 */
@Component
public class N8nResponseMapper {

    public N8nAgentResponse toResponse(String workflowId,
                                        QaAgentResult agentResult,
                                        N8nAgentRequest request) {

        List<N8nStepResult> steps = agentResult.steps().stream()
                .map(this::toStepResult)
                .toList();

        String  feature            = agentResult.testCases()      != null ? agentResult.testCases().feature()                   : null;
        Integer testCasesCount     = agentResult.testCases()      != null ? agentResult.testCases().testCases().size()           : null;
        String  generatedClassName = agentResult.automationCode() != null ? agentResult.automationCode().className()            : null;
        String  relativePath       = agentResult.automationCode() != null ? agentResult.automationCode().relativePath()         : null;
        String  writtenFilePath    = findWrittenFilePath(agentResult, relativePath);

        String  executionStatus    = null;
        Integer executionExitCode  = null;
        RunTestsResponse exec = agentResult.executionResult();
        if (exec != null) {
            executionStatus   = exec.status();
            executionExitCode = exec.exitCode();
        }

        return new N8nAgentResponse(
                workflowId,
                agentResult.status(),
                buildSummary(agentResult.status(), steps),
                request.requirement(),
                request.useRag(),
                steps,
                feature,
                testCasesCount,
                generatedClassName,
                relativePath,
                writtenFilePath,
                executionStatus,
                executionExitCode,
                null
        );
    }

    public N8nAgentResponse toValidationError(String workflowId,
                                               String requirement,
                                               String message) {
        return new N8nAgentResponse(
                workflowId,
                "FAILED",
                "Validation failed",
                requirement,
                false,
                null,
                null, null, null, null, null, null, null,
                new N8nErrorResponse("INVALID_N8N_REQUEST", message)
        );
    }

    // ─────────────────────────────────────────────────────────────────────────

    private N8nStepResult toStepResult(QaAgentStep step) {
        Long durationMs = null;
        if (step.getStartedAt() != null && step.getCompletedAt() != null) {
            durationMs = Duration.between(step.getStartedAt(), step.getCompletedAt()).toMillis();
        }
        String summary = step.getErrorMessage() != null ? step.getErrorMessage() : step.getSummary();
        return new N8nStepResult(step.getName(), step.getStatus(), summary, durationMs);
    }

    private String findWrittenFilePath(QaAgentResult result, String relativePath) {
        if (relativePath == null) return null;
        boolean written = result.steps().stream()
                .anyMatch(s -> "WRITE_TO_FRAMEWORK".equals(s.getName())
                            && "COMPLETED".equals(s.getStatus()));
        return written ? relativePath : null;
    }

    private String buildSummary(String status, List<N8nStepResult> steps) {
        long completed = steps.stream().filter(s -> "COMPLETED".equals(s.status())).count();
        long failed    = steps.stream().filter(s -> "FAILED".equals(s.status())).count();
        return switch (status) {
            case "COMPLETED" -> String.format("Pipeline completed — %d step(s) passed.", completed);
            case "PARTIAL"   -> String.format("Pipeline partially completed — %d passed, %d failed.", completed, failed);
            default          -> "Pipeline failed. Check step errors for details.";
        };
    }
}
