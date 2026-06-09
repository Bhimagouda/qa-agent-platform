package com.qaagent.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the QA Agent Backend service.
 *
 * @ConfigurationPropertiesScan tells Spring to automatically discover all
 * classes annotated with @ConfigurationProperties in this package tree,
 * so we don't need to register them manually.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AgentBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentBackendApplication.class, args);
    }
}
