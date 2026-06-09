package com.qaagent.backend.controller;

import com.qaagent.backend.dto.GenerateAutomationCodeRequest;
import com.qaagent.backend.dto.GenerateAutomationCodeResponse;
import com.qaagent.backend.dto.GenerateTestCasesRequest;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.service.AutomationCodeGeneratorService;
import com.qaagent.backend.service.TestCaseGeneratorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles the AI-agent generation APIs.
 *
 * @RestController  – marks this class as a controller where every method
 *                    returns a JSON response body automatically.
 * @RequestMapping  – all routes in this class are prefixed with /api/agent.
 *
 * Two endpoints:
 *   POST /api/agent/test-cases/generate      – requirement → test cases
 *   POST /api/agent/automation-code/generate – test cases  → Java source file
 */
@RestController
@RequestMapping("/api/agent")
public class AgentController {

    // Spring injects these services via constructor injection (preferred over @Autowired).
    private final TestCaseGeneratorService testCaseGeneratorService;
    private final AutomationCodeGeneratorService automationCodeGeneratorService;

    public AgentController(TestCaseGeneratorService testCaseGeneratorService,
                           AutomationCodeGeneratorService automationCodeGeneratorService) {
        this.testCaseGeneratorService      = testCaseGeneratorService;
        this.automationCodeGeneratorService = automationCodeGeneratorService;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // POST /api/agent/test-cases/generate
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Accepts a plain-English requirement and returns a list of test cases.
     *
     * @Valid triggers bean-validation on the request body.
     * If "requirement" is blank, Spring returns 400 before this method runs.
     *
     * Example request:
     *   { "requirement": "User should login using mobile number and OTP" }
     *
     * Example response:
     *   { "feature": "User Login", "testCases": [ ... ] }
     */
    @PostMapping("/test-cases/generate")
    public ResponseEntity<GenerateTestCasesResponse> generateTestCases(
            @Valid @RequestBody GenerateTestCasesRequest request) {

        GenerateTestCasesResponse response = testCaseGeneratorService.generate(request);
        return ResponseEntity.ok(response);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // POST /api/agent/automation-code/generate
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Converts a list of TestCase objects into a ready-to-compile Java
     * RestAssured + TestNG test class.
     *
     * Typical flow:
     *   1. Call /test-cases/generate → get GenerateTestCasesResponse.
     *   2. Pass that response body (feature + testCases) here as the request.
     *   3. Receive back a className, relativePath, and the full Java source.
     *   4. Optionally send the result to POST /api/agent/framework/write-test.
     */
    @PostMapping("/automation-code/generate")
    public ResponseEntity<GenerateAutomationCodeResponse> generateAutomationCode(
            @Valid @RequestBody GenerateAutomationCodeRequest request) {

        GenerateAutomationCodeResponse response = automationCodeGeneratorService.generate(request);
        return ResponseEntity.ok(response);
    }
}
