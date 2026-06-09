package com.qaagent.backend.dto;

/**
 * Response body for POST /api/agent/automation-code/generate
 *
 * Example JSON:
 * {
 *   "className":    "OtpLoginApiTest",
 *   "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java",
 *   "code":         "package qa.test; ..."
 * }
 *
 * The "code" field contains the full Java source as a single string.
 * Pass this object directly to POST /api/agent/framework/write-test
 * to write the file into the api-automation framework.
 */
public record GenerateAutomationCodeResponse(
        String className,
        String relativePath,
        String code
) {}
