package com.qaagent.backend.agent;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.qaagent.backend.dto.GenerateAutomationCodeResponse;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.dto.RunTestsResponse;

import java.util.List;

/**
 * Response from POST /api/agent/run
 *
 * status:
 *   COMPLETED — all requested steps succeeded
 *   PARTIAL   — some steps succeeded, at least one failed and caused downstream skips
 *   FAILED    — no steps completed successfully
 *
 * steps: one entry per executed step, in canonical pipeline order.
 *
 * testCases / automationCode / executionResult: step outputs, omitted when null.
 *
 * nextSuggestedAction: human-readable hint for what to do next.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record QaAgentResult(
        String status,
        List<QaAgentStep> steps,
        GenerateTestCasesResponse testCases,
        GenerateAutomationCodeResponse automationCode,
        RunTestsResponse executionResult,
        String nextSuggestedAction
) {}
