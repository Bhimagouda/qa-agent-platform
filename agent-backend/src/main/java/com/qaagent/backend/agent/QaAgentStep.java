package com.qaagent.backend.agent;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)

/**
 * Tracks the execution of a single pipeline step.
 *
 * Lifecycle:
 *   PENDING → IN_PROGRESS → COMPLETED
 *                         → FAILED
 *                         → SKIPPED   (upstream step failed)
 *
 * The lifecycle methods (markInProgress, markCompleted, etc.) are package-private
 * so only QaAgentOrchestrator can drive them. Getters are public for JSON serialization.
 */
public class QaAgentStep {

    private final String name;
    private String status;
    private Instant startedAt;
    private Instant completedAt;
    private String summary;
    private String errorMessage;

    public QaAgentStep(String name) {
        this.name   = name;
        this.status = "PENDING";
    }

    void markInProgress() {
        this.status    = "IN_PROGRESS";
        this.startedAt = Instant.now();
    }

    void markCompleted(String summary) {
        this.status      = "COMPLETED";
        this.completedAt = Instant.now();
        this.summary     = summary;
    }

    void markFailed(String errorMessage) {
        this.status       = "FAILED";
        this.completedAt  = Instant.now();
        this.errorMessage = errorMessage;
    }

    void markSkipped(String reason) {
        this.status  = "SKIPPED";
        this.summary = reason;
    }

    // ── getters (used by Jackson for JSON serialization) ──────────────

    public String  getName()         { return name; }
    public String  getStatus()       { return status; }
    public Instant getStartedAt()    { return startedAt; }
    public Instant getCompletedAt()  { return completedAt; }
    public String  getSummary()      { return summary; }
    public String  getErrorMessage() { return errorMessage; }
}
