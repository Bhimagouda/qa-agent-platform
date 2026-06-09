package com.qaagent.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds the "ai" section from application.yml into a Java object.
 *
 * Picked up automatically by @ConfigurationPropertiesScan on AgentBackendApplication.
 *
 * application.yml section:
 *   ai:
 *     mock-mode: false
 *     test-case-provider: gemini
 *     model:
 *       gemini: gemini-1.5-flash
 *     temperature: 0.2
 *     max-output-tokens: 4096
 *     timeout-seconds: 60
 */
@ConfigurationProperties(prefix = "ai")
public class AiConfig {

    private boolean mockMode = false;
    private String testCaseProvider = "gemini";
    private ModelConfig model = new ModelConfig();
    private double temperature = 0.2;
    private int maxOutputTokens = 4096;
    private int timeoutSeconds = 60;

    public static class ModelConfig {
        private String gemini = "gemini-2.0-flash-lite";
        private String groq   = "llama-3.3-70b-versatile";

        public String getGemini() { return gemini; }
        public void setGemini(String gemini) { this.gemini = gemini; }

        public String getGroq() { return groq; }
        public void setGroq(String groq) { this.groq = groq; }
    }

    public boolean isMockMode() { return mockMode; }
    public void setMockMode(boolean mockMode) { this.mockMode = mockMode; }

    public String getTestCaseProvider() { return testCaseProvider; }
    public void setTestCaseProvider(String testCaseProvider) { this.testCaseProvider = testCaseProvider; }

    public ModelConfig getModel() { return model; }
    public void setModel(ModelConfig model) { this.model = model; }

    public double getTemperature() { return temperature; }
    public void setTemperature(double temperature) { this.temperature = temperature; }

    public int getMaxOutputTokens() { return maxOutputTokens; }
    public void setMaxOutputTokens(int maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }

    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
}
