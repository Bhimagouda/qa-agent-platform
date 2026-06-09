package com.qaagent.backend.rag.parser;

import com.qaagent.backend.exception.AgentException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Parses .pdf files using Apache PDFBox 3.x.
 *
 * Extracts all text layers from the PDF. This works for:
 *   - Text-based PDFs (exported from Word, Confluence, editors)
 *   - PDFs with selectable/copy-pasteable text
 *
 * Does NOT work for:
 *   - Scanned image PDFs (no text layer)
 *   - Password-protected PDFs
 *
 * If no text is found, throws AgentException with a clear action message.
 */
@Component
public class PdfDocumentParser implements DocumentParser {

    @Override
    public boolean supports(String fileName) {
        return fileName != null && fileName.toLowerCase().endsWith(".pdf");
    }

    @Override
    public String parse(MultipartFile file) throws IOException {
        // Loader.loadPDF() is the PDFBox 3.x API (PDDocument.load() was removed in 3.0)
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            if (text == null || text.isBlank()) {
                throw new AgentException(
                        "PDF '" + file.getOriginalFilename() + "' has no readable text. " +
                        "It may be a scanned image PDF. " +
                        "Copy-paste the text content and use POST /api/rag/ingest-text instead.");
            }

            return text;
        }
    }
}
