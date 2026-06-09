package com.qaagent.backend.util;

import com.qaagent.backend.exception.PathTraversalException;

import java.nio.file.Path;

/**
 * Utility that ensures a caller-supplied relative path cannot escape
 * the configured framework root directory.
 *
 * Attack we're defending against:
 *   relativePath = "../../etc/passwd"
 *   After resolve + normalize this becomes /etc/passwd, which is outside
 *   the framework root → we reject it.
 */
public class PathValidator {

    // Private constructor: this is a pure utility class, never instantiated.
    private PathValidator() {}

    /**
     * Validates that the resolved absolute path starts with the framework root.
     *
     * @param frameworkRoot  absolute path to the api-automation directory
     * @param relativePath   caller-supplied path (e.g. "src/test/java/qa/test/Foo.java")
     * @throws PathTraversalException if the path escapes the root
     */
    public static void validate(String frameworkRoot, String relativePath) {

        // Quick string check – reject anything containing ".." immediately.
        // This catches the most obvious traversal attempts before we even touch the filesystem.
        if (relativePath.contains("..")) {
            throw new PathTraversalException(relativePath);
        }

        // Normalise both paths so symlinks and redundant separators are resolved.
        Path root   = Path.of(frameworkRoot).toAbsolutePath().normalize();
        Path target = root.resolve(relativePath).toAbsolutePath().normalize();

        // The resolved target MUST be inside (or equal to) the root.
        if (!target.startsWith(root)) {
            throw new PathTraversalException(relativePath);
        }
    }

    /**
     * Returns the fully resolved absolute Path after validation.
     * Callers should use this instead of re-resolving themselves.
     */
    public static Path resolveAndValidate(String frameworkRoot, String relativePath) {
        validate(frameworkRoot, relativePath);
        return Path.of(frameworkRoot).toAbsolutePath().normalize().resolve(relativePath);
    }
}
