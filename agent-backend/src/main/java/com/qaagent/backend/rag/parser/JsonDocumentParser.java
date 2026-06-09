package com.qaagent.backend.rag.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Parses .json files (e.g. OpenAPI / Swagger specs, Postman collections).
 *
 * The file is parsed and re-serialized as indented JSON so that:
 *   - Malformed JSON is caught immediately with a clear error.
 *   - API endpoint names, paths, and schema field names are preserved.
 *   - Whitespace is normalised so the chunker splits consistently.
 */
@Component
public class JsonDocumentParser implements DocumentParser {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public boolean supports(String fileName) {
        return fileName != null && fileName.toLowerCase().endsWith(".json");
    }

    @Override
    public String parse(MultipartFile file) throws IOException {
        JsonNode tree = objectMapper.readTree(file.getInputStream());
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(tree);
    }
}
