package com.qaagent.backend.rag.parser;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Parses .yaml and .yml files (e.g. OpenAPI 3 specs, application configs).
 *
 * Returns the raw YAML text as-is. YAML is already human-readable and
 * preserves indentation-based structure that is meaningful for the LLM.
 */
@Component
public class YamlDocumentParser implements DocumentParser {

    @Override
    public boolean supports(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase();
        return lower.endsWith(".yaml") || lower.endsWith(".yml");
    }

    @Override
    public String parse(MultipartFile file) throws IOException {
        return new String(file.getBytes(), StandardCharsets.UTF_8);
    }
}
