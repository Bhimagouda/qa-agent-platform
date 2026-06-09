package com.qaagent.backend.ai.validator;

import com.qaagent.backend.dto.GenerateTestCasesResponse;
import com.qaagent.backend.dto.TestCase;
import com.qaagent.backend.exception.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Validates that the parsed AI response is structurally complete before
 * it is returned to the caller.
 *
 * Checks:
 *  - feature is not blank
 *  - testCases list is not empty
 *  - each TestCase has title, priority, type, steps, expectedResult, automationCandidate
 */
@Component
public class AiJsonValidator {

    private static final Logger log = LoggerFactory.getLogger(AiJsonValidator.class);

    /**
     * Validates the response. Throws AiProviderException if anything is missing or blank.
     *
     * @param response parsed response from the AI
     * @param provider provider name used in error messages (e.g. "gemini")
     */
    public void validate(GenerateTestCasesResponse response, String provider) {
        if (isBlank(response.feature())) {
            fail("feature is blank or missing", provider);
        }
        if (response.testCases() == null || response.testCases().isEmpty()) {
            fail("testCases list is empty or missing", provider);
        }
        for (int i = 0; i < response.testCases().size(); i++) {
            validateTestCase(response.testCases().get(i), i, provider);
        }
        log.info("[AI] validator | All {} test cases passed validation", response.testCases().size());
    }

    private void validateTestCase(TestCase tc, int index, String provider) {
        String pos = "testCases[" + index + "]";

        if (isBlank(tc.title()))          fail(pos + ".title is blank or missing",          provider);
        if (isBlank(tc.priority()))        fail(pos + ".priority is blank or missing",        provider);
        if (isBlank(tc.type()))            fail(pos + ".type is blank or missing",            provider);
        if (tc.steps() == null || tc.steps().isEmpty())
                                           fail(pos + ".steps is empty or missing",           provider);
        if (isBlank(tc.expectedResult()))  fail(pos + ".expectedResult is blank or missing",  provider);
        if (tc.automationCandidate() == null)
                                           fail(pos + ".automationCandidate is missing",      provider);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private void fail(String detail, String provider) {
        log.error("[AI] validator | Validation failed: {}", detail);
        throw new AiProviderException(
                "INVALID_RESPONSE",
                "AI response is missing required data — " + detail,
                provider
        );
    }
}
