package com.qaagent.backend.n8n.controller;

import com.qaagent.backend.n8n.dto.N8nAgentRequest;
import com.qaagent.backend.n8n.dto.N8nAgentResponse;
import com.qaagent.backend.n8n.service.N8nAgentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * n8n-facing REST endpoints.
 *
 * POST /api/n8n/qa-agent/run
 *   Runs the QA Agent pipeline with boolean flags instead of an action list.
 *   Always returns HTTP 200 so n8n's HTTP Request node does not stop on pipeline failures.
 *   Use the "status" field in an IF node to branch on COMPLETED vs FAILED.
 *
 * GET /api/n8n/health
 *   Lightweight health check for n8n "Test Connection" workflows.
 */
@RestController
@RequestMapping("/api/n8n")
public class N8nAgentController {

    private final N8nAgentService service;

    public N8nAgentController(N8nAgentService service) {
        this.service = service;
    }

    @PostMapping("/qa-agent/run")
    public ResponseEntity<N8nAgentResponse> run(@RequestBody N8nAgentRequest request) {
        return ResponseEntity.ok(service.run(request));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status",   "UP",
                "service",  "qa-agent-backend",
                "n8nReady", true
        ));
    }
}
