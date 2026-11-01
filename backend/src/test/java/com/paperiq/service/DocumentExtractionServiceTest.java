package com.paperiq.service;

import com.paperiq.web.ApiException;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class DocumentExtractionServiceTest {
    private final DocumentExtractionService extractor = new DocumentExtractionService("tesseract");

    @Test
    void extractsPlainText() {
        var file = new MockMultipartFile("file", "paper.txt", "text/plain", "1. Define inheritance in Java.".getBytes());
        assertTrue(extractor.extract(file).contains("Define inheritance"));
    }

    @Test
    void extractsPdfText() throws Exception {
        byte[] bytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage());
            try (PDPageContentStream content = new PDPageContentStream(doc, doc.getPage(0))) {
                content.beginText(); content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700); content.showText("1. Define a Java class."); content.endText();
            }
            doc.save(out); bytes = out.toByteArray();
        }
        var file = new MockMultipartFile("file", "paper.pdf", "application/pdf", bytes);
        assertTrue(extractor.extract(file).contains("Define a Java class"));
    }

    @Test
    void extractsDocxParagraphs() throws Exception {
        byte[] bytes;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.createParagraph().createRun().setText("1. Explain inheritance in Java.");
            doc.write(out); bytes = out.toByteArray();
        }
        var file = new MockMultipartFile("file", "paper.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", bytes);
        assertTrue(extractor.extract(file).contains("Explain inheritance"));
    }

    @Test
    void extractsPptxText() throws Exception {
        byte[] bytes;
        try (XMLSlideShow deck = new XMLSlideShow(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSLFTextShape shape = deck.createSlide().createTextBox();
            shape.setText("1. Define an interface in Java.");
            deck.write(out); bytes = out.toByteArray();
        }
        var file = new MockMultipartFile("file", "paper.pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", bytes);
        assertTrue(extractor.extract(file).contains("Define an interface"));
    }

    @Test
    void reportsCorruptPdfClearly() {
        var file = new MockMultipartFile("file", "paper.pdf", "application/pdf", "not a pdf".getBytes());
        assertThrows(ApiException.class, () -> extractor.extract(file));
    }

    @Test
    void explainsOcrUnavailableForImage() throws Exception {
        byte[] image;
        try (var out = new ByteArrayOutputStream()) {
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", out);
            image = out.toByteArray();
        }
        var service = new DocumentExtractionService("paperiq-missing-ocr-binary");
        var file = new MockMultipartFile("file", "scan.png", "image/png", image);
        assertTrue(assertThrows(ApiException.class, () -> service.extract(file)).getMessage().contains("Tesseract"));
    }
}
