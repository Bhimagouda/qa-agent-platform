package com.qaagent.backend.rag.parser;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Strategy interface for turning an uploaded file into a plain-text string
 * that can be chunked and embedded by the RAG pipeline.
 *
 * Each implementation handles one or more file extensions.
 * DocumentParserFactory selects the right implementation at runtime.
 */
public interface DocumentParser {

    /**
     * Returns true if this parser can handle the given file name.
     * Matching is done on the file extension (case-insensitive).
     */
    boolean supports(String fileName);

    /**
     * Extracts all readable text from the file.
     *
     * @param file the uploaded file
     * @return plain text suitable for embedding (never null, but may be empty)
     * @throws IOException if the file cannot be read
     */
    String parse(MultipartFile file) throws IOException;
}
