package com.qaagent.backend.rag.parser;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Parses .md (Markdown) files.
 *
 * Returns the raw Markdown text as-is — the embedding model and LLM both
 * understand Markdown syntax without stripping it, and preserving headers,
 * bullet points, and code blocks improves semantic retrieval quality.
 */
@Component
public class MarkdownDocumentParser implements DocumentParser {

    @Override
    public boolean supports(String fileName) {
        return fileName != null && fileName.toLowerCase().endsWith(".md");
    }

    @Override
    public String parse(MultipartFile file) throws IOException {
        return new String(file.getBytes(), StandardCharsets.UTF_8);
    }
}
