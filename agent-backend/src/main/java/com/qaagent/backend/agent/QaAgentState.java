package com.qaagent.backend.agent;

import com.qaagent.backend.dto.GenerateAutomationCodeResponse;
import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.dto.RunTestsResponse;

import java.util.ArrayList;
import java.util.List;

/**
 * Mutable state bucket that flows through the orchestrator pipeline.
 *
 * Each step writes its output here so downstream steps can consume it:
 *   RAG_SEARCH              → ragContext
 *   GENERATE_TEST_CASES     → generatedTestCases
 *   GENERATE_AUTOMATION_CODE → generatedAutomationCode
 *   WRITE_TO_FRAMEWORK       → writtenFilePath
 *   RUN_TESTS                → executionResult
 *
 * This class is intentionally not a record — steps mutate it as the pipeline progresses.
 * It is never serialized to JSON (QaAgentResult is the serialized response).
 */
public class QaAgentState {

    private final String requirement;
    private String ragContext = "";
    private GenerateTestCasesResponse generatedTestCases;
    private GenerateAutomationCodeResponse generatedAutomationCode;
    private String writtenFilePath;
    private RunTestsResponse executionResult;
    private final List<String> errors = new ArrayList<>();

    public QaAgentState(String requirement) {
        this.requirement = requirement;
    }

    public String getRequirement()                           { return requirement; }

    public String getRagContext()                            { return ragContext; }
    public void   setRagContext(String ragContext)           { this.ragContext = ragContext; }

    public GenerateTestCasesResponse getGeneratedTestCases()                              { return generatedTestCases; }
    public void                      setGeneratedTestCases(GenerateTestCasesResponse r)   { this.generatedTestCases = r; }

    public GenerateAutomationCodeResponse getGeneratedAutomationCode()                                 { return generatedAutomationCode; }
    public void                           setGeneratedAutomationCode(GenerateAutomationCodeResponse r) { this.generatedAutomationCode = r; }

    public String getWrittenFilePath()                       { return writtenFilePath; }
    public void   setWrittenFilePath(String path)            { this.writtenFilePath = path; }

    public RunTestsResponse getExecutionResult()             { return executionResult; }
    public void             setExecutionResult(RunTestsResponse r) { this.executionResult = r; }

    public List<String> getErrors()                          { return errors; }
    public void         addError(String msg)                 { this.errors.add(msg); }
}
