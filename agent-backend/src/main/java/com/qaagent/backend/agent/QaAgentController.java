package com.qaagent.backend.agent;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes the QA Agent orchestration pipeline as a single REST endpoint.
 *
 * POST /api/agent/run
 *
 * All existing individual endpoints remain unchanged:
 *   POST /api/agent/test-cases/generate      — single-step generation
 *   POST /api/agent/automation-code/generate — single-step generation
 *   GET  /api/agent/framework/scan
 *   POST /api/agent/framework/write-test
 *   POST /api/agent/framework/run-tests
 */
@RestController
@RequestMapping("/api/agent")
public class QaAgentController {

    private final QaAgentOrchestrator orchestrator;

    public QaAgentController(QaAgentOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/run")
    public ResponseEntity<QaAgentResult> run(@Valid @RequestBody QaAgentRunRequest request) {
        return ResponseEntity.ok(orchestrator.run(request));
    }
}
