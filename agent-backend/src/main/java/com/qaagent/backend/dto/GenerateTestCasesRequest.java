package com.qaagent.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for POST /api/agent/test-cases/generate
 *
 * Example JSON:
 * {
 *   "requirement": "User should login using mobile number and OTP"
 * }
 */
public record GenerateTestCasesRequest(

        // @NotBlank ensures the field is present and not just whitespace.
        // Spring validates this automatically when @Valid is on the controller method.
        @NotBlank(message = "requirement must not be blank")
        String requirement
) {}
