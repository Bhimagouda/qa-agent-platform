package com.qaagent.backend.rag.parser;

import com.qaagent.backend.exception.AgentException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Selects the correct DocumentParser for an uploaded file at runtime.
 *
 * Spring automatically injects all @Component DocumentParser implementations
 * into the constructor list. To add a new file type, create a new @Component
 * class that implements DocumentParser — no changes needed here.
 *
 * Supported extensions: .txt, .md, .json, .yaml, .yml, .pdf
 */
@Component
public class DocumentParserFactory {

    private final List<DocumentParser> parsers;

    public DocumentParserFactory(List<DocumentParser> parsers) {
        this.parsers = parsers;
    }

    /**
     * Returns the first parser that supports the given file name.
     *
     * @throws AgentException (→ HTTP 400) if the file type is not supported
     */
    public DocumentParser getParser(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new AgentException("File has no name — cannot determine file type");
        }

        return parsers.stream()
                .filter(p -> p.supports(fileName))
                .findFirst()
                .orElseThrow(() -> new AgentException(
                        "Unsupported file type: '" + getExtension(fileName) + "'. " +
                        "Supported types: .txt  .md  .json  .yaml  .yml  .pdf  .docx"));
    }

    private String getExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(dot) : "(no extension)";
    }
}
