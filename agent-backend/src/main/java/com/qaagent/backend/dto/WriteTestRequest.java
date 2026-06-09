package com.qaagent.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/agent/framework/write-test
 *
 * The shape matches GenerateAutomationCodeResponse intentionally –
 * you can POST the code-generation response body directly here.
 *
 * Example JSON:
 * {
 *   "className":    "OtpLoginApiTest",
 *   "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java",
 *   "code":         "package qa.test; ..."
 * }
 */
public record WriteTestRequest(

        @NotBlank(message = "className must not be blank")
        String className,

        // Path relative to automation.framework.path – must NOT contain ".."
        @NotBlank(message = "relativePath must not be blank")
        String relativePath,

        @NotBlank(message = "code must not be blank")
        String code
) {}
