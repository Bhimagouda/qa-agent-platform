package com.qaagent.backend.n8n.dto;

import java.util.List;

/**
 * n8n-friendly response from POST /api/n8n/qa-agent/run.
 *
 * All pipeline outputs are promoted to top-level scalar fields so n8n's
 * Expression Editor can reference them without navigating nested objects:
 *
 *   {{ $json.status }}           — COMPLETED | PARTIAL | FAILED
 *   {{ $json.testCasesCount }}   — number of generated test cases
 *   {{ $json.feature }}          — detected feature name
 *   {{ $json.generatedClassName }} — Java class name of generated test
 *   {{ $json.executionStatus }}  — PASSED | FAILED (only when RUN_TESTS ran)
 *
 * Null fields are included in the JSON as null so n8n IF nodes can check them.
 */
public record N8nAgentResponse(
        String workflowId,
        String status,
        String summary,
        String requirement,
        boolean useRag,
        List<N8nStepResult> steps,
        String feature,
        Integer testCasesCount,
        String generatedClassName,
        String relativePath,
        String writtenFilePath,
        String executionStatus,
        Integer executionExitCode,
        N8nErrorResponse error
) {}
