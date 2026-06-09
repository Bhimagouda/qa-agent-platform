package com.qaagent.backend.agent;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * Request body for POST /api/agent/run
 *
 * actions — which pipeline steps to execute, in any order.
 *   The orchestrator always runs them in canonical order:
 *   GENERATE_TEST_CASES → GENERATE_AUTOMATION_CODE → WRITE_TO_FRAMEWORK → RUN_TESTS
 *
 *   Supported values:
 *     GENERATE_TEST_CASES     — call AI to produce test cases
 *     GENERATE_AUTOMATION_CODE — convert test cases to Java RestAssured code
 *     WRITE_TO_FRAMEWORK       — write the generated file into the api-automation project
 *     RUN_TESTS                — execute mvn clean test inside the framework
 *
 * useRag — run an explicit RAG_SEARCH step before test case generation
 *   and include retrieved context in the response.
 *   Note: TestCaseGeneratorService always queries RAG internally (per rag.enabled config)
 *   regardless of this flag. Setting useRag=true adds a visible step so you can see
 *   what context was retrieved.
 *
 * writeToFramework / runTests — convenience shortcuts that add WRITE_TO_FRAMEWORK /
 *   RUN_TESTS to actions without repeating the full list.
 */
public record QaAgentRunRequest(

        @NotBlank(message = "requirement must not be blank")
        String requirement,

        List<String> actions,

        boolean useRag,
        boolean writeToFramework,
        boolean runTests

) {
    // Compact constructor: default actions to generate test cases if caller sends null
    public QaAgentRunRequest {
        if (actions == null) actions = List.of("GENERATE_TEST_CASES");
    }
}
