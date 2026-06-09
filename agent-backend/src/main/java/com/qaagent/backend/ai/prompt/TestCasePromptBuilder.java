package com.qaagent.backend.ai.prompt;

import org.springframework.stereotype.Component;

/**
 * Builds the prompt sent to the AI provider for test case generation.
 *
 * When RAG context is available it is included in the prompt so the AI
 * can reference real API endpoints, fields, and error codes from the project
 * documentation rather than making them up.
 */
@Component
public class TestCasePromptBuilder {

    /** Called when no RAG context is available. */
    public String build(String requirement) {
        return build(requirement, "");
    }

    /**
     * Called when RAG context was retrieved from the vector store.
     *
     * @param requirement  the raw business requirement from the user
     * @param ragContext   relevant document chunks (empty string if none found)
     */
    public String build(String requirement, String ragContext) {
        String contextSection = ragContext.isBlank() ? "" : """

                Project context retrieved from documentation (use this if relevant):
                %s

                Important:
                - Only reference API endpoints, fields, or error codes that appear in the context above.
                - Do not hallucinate endpoints or data fields not mentioned in the context.
                - If the context is not relevant to the requirement, ignore it.
                """.formatted(ragContext);

        return """
                You are a senior QA engineer. Generate test cases for this requirement:
                %s
                %s
                Types to cover: positive, negative, edge, validation, boundary, security.
                Generate at least 12 test cases.

                Rules:
                - Return ONLY valid JSON. No markdown, no explanation.
                - Steps must be specific and automatable via REST API.
                - expectedResult must include HTTP status code.
                - automationCandidate: true if API-automatable, false if manual only.
                - feature: 2-4 word title-case name from the requirement.

                JSON structure:
                {"feature":"","testCases":[{"title":"","priority":"High","type":"positive","steps":[""],"expectedResult":"","automationCandidate":true}]}
                """.formatted(requirement, contextSection);
    }
}
