package com.qaagent.backend.dto;

import java.util.List;

/**
 * Represents a single test case.
 *
 * automationCandidate is nullable so that test cases created before this field
 * was introduced (e.g. in mock fallback) can safely pass null.
 */
public record TestCase(
        String title,
        String priority,

        // positive / negative / edge / security / validation / boundary
        String type,

        List<String> steps,
        String expectedResult,

        // true  = can be automated via API; false = requires manual testing; null = not specified
        Boolean automationCandidate
) {}
