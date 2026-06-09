package com.qaagent.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the "automation.framework" section from application.yml into a Java object.
 *
 * Because the main class is annotated with @ConfigurationPropertiesScan,
 * Spring finds and registers this class automatically – no extra @Bean needed.
 *
 * application.yml entry:
 *   automation:
 *     framework:
 *       path: /Users/you/repos/api-automation
 */
@ConfigurationProperties(prefix = "automation.framework")
public class AutomationFrameworkConfig {

    /**
     * Absolute path to the root of the api-automation Maven project.
     * All file-write and Maven-run operations are confined to this directory.
     */
    private String path;

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }
}
