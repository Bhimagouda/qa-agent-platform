package com.qaagent.backend.dto;

import java.util.List;

/**
 * Response body for GET /api/agent/framework/scan
 *
 * Tells you whether the configured automation framework path looks like
 * a valid Maven test project and which Java packages were found.
 *
 * Example JSON:
 * {
 *   "valid": true,
 *   "pomFound": true,
 *   "srcMainFound": true,
 *   "srcTestFound": true,
 *   "testngFound": true,
 *   "detectedTestPackages": ["qa.test", "qa.test.json"],
 *   "detectedFrameworkPackages": ["qa.api", "qa.utils"]
 * }
 */
public record FrameworkScanResponse(
        boolean valid,
        boolean pomFound,
        boolean srcMainFound,
        boolean srcTestFound,
        boolean testngFound,
        List<String> detectedTestPackages,
        List<String> detectedFrameworkPackages
) {}
