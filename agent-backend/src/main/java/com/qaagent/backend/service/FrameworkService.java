package com.qaagent.backend.service;

import com.qaagent.backend.config.AutomationFrameworkConfig;
import com.qaagent.backend.dto.FrameworkScanResponse;
import com.qaagent.backend.dto.RunTestsResponse;
import com.qaagent.backend.dto.WriteTestRequest;
import com.qaagent.backend.exception.AgentException;
import com.qaagent.backend.util.PathValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * All operations that touch the api-automation framework on disk or run Maven.
 *
 * Three responsibilities:
 *   1. scan()      – inspect the framework directory structure.
 *   2. writeTest() – safely write a generated test file into the framework.
 *   3. runTests()  – execute "mvn clean test" inside the framework directory.
 */
@Service
public class FrameworkService {

    private static final Logger log = LoggerFactory.getLogger(FrameworkService.class);

    // Injected via constructor; holds automation.framework.path from application.yml
    private final AutomationFrameworkConfig config;

    public FrameworkService(AutomationFrameworkConfig config) {
        this.config = config;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 1. Scan
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Walks the configured framework directory and returns a summary of what was found.
     */
    public FrameworkScanResponse scan() {
        Path root = Path.of(config.getPath());

        boolean pomFound     = Files.exists(root.resolve("pom.xml"));
        boolean srcMainFound = Files.exists(root.resolve("src/main"));
        boolean srcTestFound = Files.exists(root.resolve("src/test"));
        boolean testngFound  = findFile(root, "testng.xml");

        List<String> testPackages      = detectPackages(root.resolve("src/test/java"));
        List<String> frameworkPackages = detectPackages(root.resolve("src/main/java"));

        // A framework is "valid" when it at least has a pom.xml and a test source tree.
        boolean valid = pomFound && srcTestFound;

        return new FrameworkScanResponse(
                valid, pomFound, srcMainFound, srcTestFound,
                testngFound, testPackages, frameworkPackages
        );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 2. Write test
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Writes the generated Java source file into the api-automation framework.
     *
     * Safety guarantees:
     *   - PathValidator rejects any relativePath containing ".." or escaping the root.
     *   - If the file already exists a ".bak" backup is created before overwriting.
     *   - Parent directories are created automatically.
     *
     * @param request  contains className, relativePath, and the Java source code
     */
    public void writeTest(WriteTestRequest request) {
        // Validate first – throws PathTraversalException if the path is suspicious
        Path targetPath = PathValidator.resolveAndValidate(config.getPath(), request.relativePath());

        try {
            // Backup existing file so work is never silently lost
            if (Files.exists(targetPath)) {
                Path backup = targetPath.resolveSibling(targetPath.getFileName() + ".bak");
                Files.copy(targetPath, backup, StandardCopyOption.REPLACE_EXISTING);
                log.info("Backed up existing file to {}", backup);
            }

            // Ensure parent directories exist (e.g. src/test/java/qa/test/)
            Files.createDirectories(targetPath.getParent());

            // Write the generated source code
            Files.writeString(targetPath, request.code());
            log.info("Wrote test file: {}", targetPath);

        } catch (IOException e) {
            throw new AgentException("Failed to write test file: " + e.getMessage(), e);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 3. Run tests
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Runs "mvn clean test" inside the framework directory using ProcessBuilder.
     *
     * ProcessBuilder launches a child process directly (not through a shell by
     * default), so we wrap the command in /bin/sh to ensure the system PATH
     * (where mvn lives) is available.
     *
     * The method waits for the process to finish, captures all output, and
     * returns PASSED/FAILED based on the Maven exit code (0 = success).
     */
    public RunTestsResponse runTests() {
        Path frameworkRoot = Path.of(config.getPath());
        List<String> command = buildMavenCommand(frameworkRoot);

        log.info("Running: {} in {}", command, frameworkRoot);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(new File(config.getPath()));
        // Merge stderr into stdout so logs appear in one stream
        pb.redirectErrorStream(true);

        try {
            Process process = pb.start();

            // Read all output BEFORE calling waitFor() to prevent the process
            // from blocking when the output buffer fills up.
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode  = process.waitFor();

            String status = (exitCode == 0) ? "PASSED" : "FAILED";
            log.info("Maven finished with exit code {} ({})", exitCode, status);

            return new RunTestsResponse(status, exitCode, output);

        } catch (IOException | InterruptedException e) {
            // Restore interrupted status if InterruptedException
            Thread.currentThread().interrupt();
            throw new AgentException("Failed to run Maven: " + e.getMessage(), e);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Returns the Maven command to use.
     * Prefers the Maven wrapper (./mvnw) if present in the framework root
     * because it guarantees the correct Maven version without a global install.
     * Falls back to the system mvn via /bin/sh so PATH is inherited.
     */
    private List<String> buildMavenCommand(Path frameworkRoot) {
        Path mvnWrapper = frameworkRoot.resolve("mvnw");
        if (Files.exists(mvnWrapper)) {
            log.info("Using Maven wrapper: {}", mvnWrapper);
            return List.of(mvnWrapper.toAbsolutePath().toString(), "clean", "test");
        }

        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            return List.of("cmd.exe", "/c", "mvn clean test");
        }
        // On macOS / Linux wrap in /bin/sh so the shell resolves mvn from PATH
        return List.of("/bin/sh", "-c", "mvn clean test");
    }

    /**
     * Walks javaRoot (e.g. src/test/java) and collects all unique package names
     * by converting subdirectory paths to dot-separated package strings.
     *
     * Example: src/test/java/qa/test/json → "qa.test.json"
     */
    private List<String> detectPackages(Path javaRoot) {
        if (!Files.exists(javaRoot)) {
            return List.of();
        }

        Set<String> packages = new HashSet<>();
        try {
            Files.walk(javaRoot)
                    .filter(p -> p.toString().endsWith(".java"))
                    .forEach(p -> {
                        Path parent   = p.getParent();
                        Path relative = javaRoot.relativize(parent);
                        String pkg    = relative.toString().replace(File.separatorChar, '.');
                        if (!pkg.isBlank()) {
                            packages.add(pkg);
                        }
                    });
        } catch (IOException e) {
            log.warn("Could not scan packages under {}: {}", javaRoot, e.getMessage());
        }

        return new ArrayList<>(packages);
    }

    /**
     * Returns true if a file with the given name exists anywhere under root.
     */
    private boolean findFile(Path root, String fileName) {
        try {
            return Files.walk(root)
                    .anyMatch(p -> p.getFileName().toString().equals(fileName));
        } catch (IOException e) {
            return false;
        }
    }
}
