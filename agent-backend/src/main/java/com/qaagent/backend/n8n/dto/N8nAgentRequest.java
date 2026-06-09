package com.qaagent.backend.n8n.dto;

/**
 * Request body for POST /api/n8n/qa-agent/run
 *
 * Uses boolean flags instead of the internal "actions" list so n8n workflow
 * authors do not need to know the canonical action names.
 *
 * callbackUrl (optional): if non-blank, the final result is POSTed to this URL
 * after the pipeline finishes. A callback failure does not affect the main response.
 */
public record N8nAgentRequest(
        String requirement,
        boolean useRag,
        boolean generateTestCases,
        boolean generateAutomationCode,
        boolean writeToFramework,
        boolean runTests,
        String callbackUrl
) {}
