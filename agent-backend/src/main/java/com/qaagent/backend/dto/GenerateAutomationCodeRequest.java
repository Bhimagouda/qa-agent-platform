package com.qaagent.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Request body for POST /api/agent/automation-code/generate
 *
 * Typically you take the response from /api/agent/test-cases/generate
 * and forward it here as-is.
 *
 * Example JSON:
 * {
 *   "feature": "OTP Login",
 *   "testCases": [ { "title": "...", "priority": "High", ... } ]
 * }
 */
public record GenerateAutomationCodeRequest(

        @NotBlank(message = "feature must not be blank")
        String feature,

        @NotEmpty(message = "testCases must not be empty")
        List<TestCase> testCases
) {}
