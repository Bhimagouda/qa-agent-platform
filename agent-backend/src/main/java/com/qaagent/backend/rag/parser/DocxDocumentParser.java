package com.qaagent.backend.rag.parser;

import com.qaagent.backend.exception.AgentException;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Component
public class DocxDocumentParser implements DocumentParser {

    @Override
    public boolean supports(String fileName) {
        return fileName != null && fileName.toLowerCase().endsWith(".docx");
    }

    @Override
    public String parse(MultipartFile file) throws IOException {
        try (XWPFDocument doc = new XWPFDocument(file.getInputStream());
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {

            String text = extractor.getText();
            if (text == null || text.isBlank()) {
                throw new AgentException(
                        "Word document '" + file.getOriginalFilename() + "' has no readable text. " +
                        "It may contain only images or embedded objects.");
            }
            return text;
        }
    }
}
