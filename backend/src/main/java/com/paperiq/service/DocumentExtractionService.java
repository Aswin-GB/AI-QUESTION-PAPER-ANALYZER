package com.paperiq.service;

import com.paperiq.web.ApiException;
import com.paperiq.web.DocumentParsingException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;

@Service
public class DocumentExtractionService implements DocumentTextExtractor {
    private static final Logger log = LoggerFactory.getLogger(DocumentExtractionService.class);
    private final String tesseractCommand;
    public DocumentExtractionService(@Value("${paperiq.ocr.command:tesseract}") String tesseractCommand) {
        this.tesseractCommand = resolveOcrCommand(tesseractCommand);
    }

    private String resolveOcrCommand(String configuredCommand) {
        if (!"tesseract".equalsIgnoreCase(configuredCommand) || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"))
            return configuredCommand;
        String programFiles = System.getenv().getOrDefault("ProgramFiles", "C:\\Program Files");
        Path installedBinary = Paths.get(programFiles, "Tesseract-OCR", "tesseract.exe");
        return Files.isExecutable(installedBinary) ? installedBinary.toString() : configuredCommand;
    }

    @Override
    public String extract(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        try {
            if (name.endsWith(".pdf")) return extractPdf(file.getBytes());
            if (name.endsWith(".docx")) {
                try (XWPFDocument document = new XWPFDocument(file.getInputStream())) {
                    StringBuilder text = new StringBuilder();
                    document.getParagraphs().forEach(p -> text.append(p.getText()).append('\n'));
                    document.getTables().forEach(t -> t.getRows().forEach(r -> r.getTableCells()
                            .forEach(c -> text.append(c.getText()).append(' '))));
                    return text.toString();
                }
            }
            if (name.endsWith(".pptx")) {
                try (XMLSlideShow deck = new XMLSlideShow(file.getInputStream())) {
                    StringBuilder text = new StringBuilder();
                    deck.getSlides().forEach(slide -> slide.getShapes().forEach(shape -> {
                        if (shape instanceof org.apache.poi.xslf.usermodel.XSLFTextShape textShape)
                            text.append(textShape.getText()).append('\n');
                    }));
                    return text.toString();
                }
            }
            if (name.endsWith(".txt")) return new String(file.getBytes(), StandardCharsets.UTF_8);
            if (name.matches(".*\\.(png|jpe?g)$")) {
                if (ImageIO.read(file.getInputStream()) == null) throw new ApiException("The image file could not be decoded.");
                return runOcr(file);
            }
            throw new ApiException("This file type is not supported. Upload PDF, DOCX, PPTX, TXT, PNG or JPG.");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Document extraction failed", ex);
            throw new DocumentParsingException("We couldn't read this document. It may be damaged or password-protected.", ex);
        }
    }

    private String extractPdf(byte[] bytes) throws IOException {
        try (var document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document);
            if (text.isBlank()) {
                PDFRenderer renderer = new PDFRenderer(document);
                StringBuilder recognized = new StringBuilder();
                for (int page = 0; page < document.getNumberOfPages(); page++) {
                    Path image = Files.createTempFile("paperiq-page-", ".png");
                    try {
                        ImageIO.write(renderer.renderImageWithDPI(page, 180), "png", image.toFile());
                        recognized.append(runOcr(image)).append('\n');
                    } finally {
                        Files.deleteIfExists(image);
                    }
                }
                text = recognized.toString();
                if (text.isBlank()) throw new ApiException("This scanned PDF contains no readable text, or OCR is unavailable.");
            }
            return text;
        }
    }

    private String runOcr(MultipartFile file) {
        Path temp = null;
        try {
            temp = Files.createTempFile("paperiq-ocr-", file.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".png") ? ".png" : ".jpg");
            Files.write(temp, file.getBytes());
            return runOcr(temp);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("Image OCR is unavailable. Install Tesseract and ensure it is available on PATH.");
        } finally {
            if (temp != null) try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
        }
    }

    private String runOcr(Path image) {
        try {
            Process process = new ProcessBuilder(tesseractCommand, image.toAbsolutePath().toString(), "stdout")
                    .redirectErrorStream(true).start();
            byte[] output;
            try (InputStream stream = process.getInputStream()) { output = stream.readAllBytes(); }
            if (process.waitFor() != 0) throw new ApiException("OCR failed. Install Tesseract and ensure it is available on PATH.");
            String text = new String(output, StandardCharsets.UTF_8);
            if (text.isBlank()) throw new ApiException("No readable text was found in the scanned document.");
            return text;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("OCR is unavailable. Install Tesseract and ensure it is available on PATH.");
        }
    }
}
