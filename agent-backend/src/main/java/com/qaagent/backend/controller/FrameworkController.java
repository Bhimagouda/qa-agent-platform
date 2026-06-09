package com.qaagent.backend.controller;

import com.qaagent.backend.dto.FrameworkScanResponse;
import com.qaagent.backend.dto.RunTestsResponse;
import com.qaagent.backend.dto.WriteTestRequest;
import com.qaagent.backend.service.FrameworkService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles all interactions with the api-automation framework on disk.
 *
 * Three endpoints:
 *   GET  /api/agent/framework/scan        – inspect the framework directory
 *   POST /api/agent/framework/write-test  – write a generated test file safely
 *   POST /api/agent/framework/run-tests   – execute mvn clean test
 */
@RestController
@RequestMapping("/api/agent/framework")
public class FrameworkController {

    private final FrameworkService frameworkService;

    public FrameworkController(FrameworkService frameworkService) {
        this.frameworkService = frameworkService;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // GET /api/agent/framework/scan
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Scans the configured automation.framework.path and reports what was found.
     *
     * Useful as a health/readiness check before attempting to write tests or
     * run Maven. If "valid" is false, fix the path in application.yml first.
     *
     * No request body needed – the path comes from application.yml.
     */
    @GetMapping("/scan")
    public ResponseEntity<FrameworkScanResponse> scan() {
        FrameworkScanResponse response = frameworkService.scan();
        return ResponseEntity.ok(response);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // POST /api/agent/framework/write-test
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Writes a generated Java test file into the api-automation framework.
     *
     * Safety:
     *   - relativePath must not contain ".." (PathValidator enforces this).
     *   - Existing files are backed up as "<filename>.bak" before overwriting.
     *   - Files cannot be written outside automation.framework.path.
     *
     * Typical flow: use the response from /automation-code/generate as the
     * request body here – the shapes are intentionally identical.
     *
     * Returns 204 No Content on success (the file is on disk; nothing to return).
     */
    @PostMapping("/write-test")
    public ResponseEntity<Void> writeTest(@Valid @RequestBody WriteTestRequest request) {
        frameworkService.writeTest(request);
        // 204 No Content – the file was written; no body needed
        return ResponseEntity.noContent().build();
    }

    // ──────────────────────────────────────────────────────────────────────────
    // POST /api/agent/framework/run-tests
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Runs "mvn clean test" inside the configured framework directory.
     *
     * This is a synchronous, blocking call – it waits for Maven to finish
     * before returning. For a suite with many tests this can take minutes.
     *
     * Returns the exit code, status (PASSED / FAILED), and the full Maven log.
     *
     * No request body – the framework path is taken from application.yml.
     */
    @PostMapping("/run-tests")
    public ResponseEntity<RunTestsResponse> runTests() {
        RunTestsResponse response = frameworkService.runTests();
        return ResponseEntity.ok(response);
    }
}
