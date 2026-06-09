package com.qaagent.backend.dto;

/**
 * Response body for POST /api/agent/framework/run-tests
 *
 * Example JSON:
 * {
 *   "status":   "PASSED",
 *   "exitCode": 0,
 *   "logs":     "[INFO] BUILD SUCCESS ..."
 * }
 */
public record RunTestsResponse(
        // "PASSED" when Maven exits with code 0, otherwise "FAILED"
        String status,
        int exitCode,
        // Full stdout + stderr captured from the Maven process
        String logs
) {}
