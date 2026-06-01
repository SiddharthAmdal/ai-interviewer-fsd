package com.aiinterviewer.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
public class DocumentParsingService {

    public String extractText(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "";
        }

        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase();

        try {
            if (name.endsWith(".pdf") || type.contains("pdf")) {
                return extractPdfText(file.getBytes());
            }
            return new String(file.getBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Failed to read uploaded file: " + ex.getMessage(), ex);
        }
    }

    private String extractPdfText(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(document).trim();
        }
    }
}
