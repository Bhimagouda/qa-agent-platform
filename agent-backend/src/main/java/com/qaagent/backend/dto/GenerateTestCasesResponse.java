package com.qaagent.backend.dto;

import java.util.List;

/**
 * Response body for POST /api/agent/test-cases/generate
 *
 * Example JSON:
 * {
 *   "feature": "OTP Login",
 *   "testCases": [ { ... }, { ... } ]
 * }
 */
public record GenerateTestCasesResponse(
        String feature,
        List<TestCase> testCases
) {}
