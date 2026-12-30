package com.paperiq.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import java.io.ByteArrayInputStream;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:paperiq-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class AnalysisApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void persistsAnalysisAndReturnsCalculatedDashboard() throws Exception {
        String payload = """
                {"paperName":"Integration test paper","subject":"Computer Science","questions":[
                "Define inheritance in Java.","Write a Java program using inheritance. [5 marks]",
                "Design an OOP application using inheritance, abstraction and polymorphism."]}
                """;
        String body = mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalQuestions").value(3))
                .andExpect(jsonPath("$.easy").value(1)).andExpect(jsonPath("$.medium").value(1))
                .andExpect(jsonPath("$.hard").value(1)).andReturn().getResponse().getContentAsString();
        JsonNode analysis = mapper.readTree(body);
        mvc.perform(get("/api/analyses/" + analysis.get("id").asText()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questions.length()").value(3));
        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalPapers").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(3))
                .andExpect(jsonPath("$.bloomLevels.CREATE").value(1));
        String questionId = analysis.get("questions").get(2).get("id").asText();
        mvc.perform(patch("/api/analyses/" + analysis.get("id").asText() + "/questions/" + questionId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bloomLevel\":\"REMEMBER\",\"difficulty\":\"EASY\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.questions[2].difficulty").value("EASY"))
                .andExpect(jsonPath("$.questions[2].predictedDifficulty").value("HARD"))
                .andExpect(jsonPath("$.questions[2].reviewedDifficulty").value("EASY"))
                .andReturn().getResponse().getContentAsString();
        byte[] excel = mvc.perform(get("/api/analyses/" + analysis.get("id").asText() + "/report.xlsx"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excel))) {
            org.junit.jupiter.api.Assertions.assertEquals(2, workbook.getNumberOfSheets());
            org.junit.jupiter.api.Assertions.assertEquals(2, ((org.apache.poi.xssf.usermodel.XSSFSheet) workbook.getSheet("Charts")).getDrawingPatriarch().getCharts().size());
        }
        byte[] pdf = mvc.perform(get("/api/analyses/" + analysis.get("id").asText() + "/report.pdf"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        try (var document = Loader.loadPDF(pdf)) {
            org.junit.jupiter.api.Assertions.assertTrue(new PDFTextStripper().getText(document).contains("Difficulty distribution"));
        }
        mvc.perform(get("/api/dashboard")).andExpect(status().isOk()).andExpect(jsonPath("$.easy").value(2));
        mvc.perform(delete("/api/analyses/" + analysis.get("id").asText())).andExpect(status().isOk());
        mvc.perform(get("/api/analyses/" + analysis.get("id").asText())).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnsupportedUploadAndMismatchedFileSignature() throws Exception {
        mvc.perform(multipart("/api/extract").file(new MockMultipartFile("file", "paper.exe", "application/octet-stream", "plain text".getBytes())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Unsupported format")));
        mvc.perform(multipart("/api/extract").file(new MockMultipartFile("file", "paper.pdf", "application/pdf", "not pdf".getBytes())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("does not match")));
    }

    @Test
    void allowsUploadFromLoopbackFrontendOrigin() throws Exception {
        mvc.perform(multipart("/api/extract")
                        .file(new MockMultipartFile("file", "paper.txt", "text/plain", "1. Define an algorithm.".getBytes()))
                        .header("Origin", "http://127.0.0.1:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5173"))
                .andExpect(jsonPath("$.questions[0]").value("Define an algorithm."));
    }

    @Test
    void rejectsQuestionlessPaper() throws Exception {
        mvc.perform(post("/api/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paperName\":\"Empty\",\"subject\":\"\",\"questions\":[]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
    }
}
