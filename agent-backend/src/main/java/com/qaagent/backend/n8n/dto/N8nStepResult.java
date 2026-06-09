package com.qaagent.backend.n8n.dto;

/**
 * Flattened representation of a single pipeline step inside N8nAgentResponse.
 *
 * durationMs is null for SKIPPED or PENDING steps that never started.
 * summary carries the step summary on success or the errorMessage on failure.
 *
 * n8n Expression: {{ $json.steps[0].status }}
 */
public record N8nStepResult(
        String name,
        String status,
        String summary,
        Long durationMs
) {}
