package com.paperiq.service;

import com.paperiq.domain.PaperAnalysis;
import com.paperiq.domain.Question;
import com.paperiq.repository.PaperAnalysisRepository;
import com.paperiq.web.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageContentStream.AppendMode;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

@Service
public class ReportService {
    private final PaperAnalysisRepository repository;
    public ReportService(PaperAnalysisRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public byte[] pdf(UUID id) {
        PaperAnalysis paper = find(id);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            lines.add("PaperIQ | Question Paper Analysis");
            lines.add("Paper: " + safe(paper.getPaperName()));
            lines.add("Subject: " + safe(paper.getSubject()));
            lines.add("Total questions: " + paper.getQuestions().size());
            int total = paper.getQuestions().size();
            lines.add("Easy: " + percent(count(paper, "EASY"), total) + "% (" + count(paper, "EASY") + ") | Medium: "
                    + percent(count(paper, "MEDIUM"), total) + "% (" + count(paper, "MEDIUM") + ") | Hard: "
                    + percent(count(paper, "HARD"), total) + "% (" + count(paper, "HARD") + ")");
            lines.add("Bloom's taxonomy: " + bloomSummary(paper));
            lines.add("Observation: " + observation(paper));
            lines.add("");
            for (Question q : paper.getQuestions()) {
                lines.add(q.getQuestionNumber() + ". " + safe(q.getText()));
                lines.add("   " + q.getEffectiveBloomLevel() + " | " + q.getEffectiveDifficulty() + " | " + q.getComplexityScore() + "/10");
                lines.add("   " + safe(q.getExplanation()));
                lines.add("");
            }
            for (int offset = 0; offset < lines.size();) {
                PDPage page = new PDPage();
                doc.addPage(page);
                int capacity = offset == 0 ? 24 : 45;
                int end = Math.min(offset + capacity, lines.size());
                try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 13);
                stream.newLineAtOffset(50, 750);
                for (int i = offset; i < end; i++) {
                    if (i != offset) stream.newLineAtOffset(0, -15);
                    stream.showText(lines.get(i).length() > 115 ? lines.get(i).substring(0, 112) + "..." : lines.get(i));
                }
                stream.endText();
                }
                if (offset == 0) drawDistributionCharts(doc, page, paper);
                offset = end;
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new ApiException("The PDF report could not be generated.");
        }
    }
    @Transactional(readOnly = true)
    public byte[] excel(UUID id) {
        PaperAnalysis paper = find(id);
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Question analysis");
            Row title = sheet.createRow(0);
            title.createCell(0).setCellValue("PaperIQ Question Paper Analysis");
            Row meta = sheet.createRow(1);
            meta.createCell(0).setCellValue("Paper"); meta.createCell(1).setCellValue(paper.getPaperName());
            meta = sheet.createRow(2);
            meta.createCell(0).setCellValue("Subject"); meta.createCell(1).setCellValue(paper.getSubject());
            meta = sheet.createRow(3);
            meta.createCell(0).setCellValue("Total questions"); meta.createCell(1).setCellValue(paper.getQuestions().size());
            meta = sheet.createRow(4);
            meta.createCell(0).setCellValue("Easy / Medium / Hard");
            meta.createCell(1).setCellValue(count(paper, "EASY") + " / " + count(paper, "MEDIUM") + " / " + count(paper, "HARD"));
            meta = sheet.createRow(5);
            meta.createCell(0).setCellValue("Difficulty percentages");
            meta.createCell(1).setCellValue(percent(count(paper, "EASY"), paper.getQuestions().size()) + "% / "
                    + percent(count(paper, "MEDIUM"), paper.getQuestions().size()) + "% / "
                    + percent(count(paper, "HARD"), paper.getQuestions().size()) + "%");
            meta = sheet.createRow(6);
            meta.createCell(0).setCellValue("Bloom distribution"); meta.createCell(1).setCellValue(bloomSummary(paper));
            XSSFSheet overview = workbook.createSheet("Charts");
            Row titleRow = overview.createRow(0);
            titleRow.createCell(0).setCellValue("Difficulty distribution");
            titleRow.createCell(1).setCellValue("Questions");
            String[] difficultyNames = {"Easy", "Medium", "Hard"};
            String[] difficultyKeys = {"EASY", "MEDIUM", "HARD"};
            for (int i = 0; i < difficultyNames.length; i++) {
                Row row = overview.createRow(i + 1);
                row.createCell(0).setCellValue(difficultyNames[i]);
                row.createCell(1).setCellValue(count(paper, difficultyKeys[i]));
            }
            Row bloomTitle = overview.createRow(7);
            bloomTitle.createCell(0).setCellValue("Bloom level");
            bloomTitle.createCell(1).setCellValue("Questions");
            int bloomRow = 8;
            for (com.paperiq.domain.BloomLevel level : com.paperiq.domain.BloomLevel.values()) {
                Row row = overview.createRow(bloomRow++);
                row.createCell(0).setCellValue(level.toString());
                row.createCell(1).setCellValue(paper.getQuestions().stream().filter(q -> q.getEffectiveBloomLevel() == level).count());
            }
            XSSFDrawing drawing = ((XSSFSheet) overview).createDrawingPatriarch();
            addBarChart(drawing, overview, "Difficulty distribution", 1, 3, 0, 8);
            addBarChart(drawing, overview, "Bloom's taxonomy", 8, 13, 7, 15);
            Row header = sheet.createRow(7);
            String[] columns = {"No.", "Question", "Marks", "Bloom level", "Difficulty", "Score", "Explanation"};
            for (int i = 0; i < columns.length; i++) header.createCell(i).setCellValue(columns[i]);
            int rowNum = 8;
            for (Question q : paper.getQuestions()) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(q.getQuestionNumber());
                row.createCell(1).setCellValue(q.getText());
                if (q.getMarks() != null) row.createCell(2).setCellValue(q.getMarks());
                row.createCell(3).setCellValue(q.getEffectiveBloomLevel().toString());
                row.createCell(4).setCellValue(q.getEffectiveDifficulty().toString());
                row.createCell(5).setCellValue(q.getComplexityScore());
                row.createCell(6).setCellValue(q.getExplanation());
            }
            for (int i = 0; i < columns.length; i++) sheet.autoSizeColumn(i);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new ApiException("The Excel report could not be generated.");
        }
    }
    private PaperAnalysis find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ApiException("Analysis not found."));
    }
    private long count(PaperAnalysis paper, String difficulty) {
        return paper.getQuestions().stream().filter(q -> q.getEffectiveDifficulty().name().equals(difficulty)).count();
    }
    private long percent(long count, int total) { return total == 0 ? 0 : Math.round(count * 1000.0 / total) / 10; }
    private String bloomSummary(PaperAnalysis paper) {
        return java.util.Arrays.stream(com.paperiq.domain.BloomLevel.values())
                .map(level -> {
                    long count = paper.getQuestions().stream().filter(q -> q.getEffectiveBloomLevel() == level).count();
                    return level + ": " + count + " (" + percent(count, paper.getQuestions().size()) + "%)";
                })
                .collect(java.util.stream.Collectors.joining(" | "));
    }
    private String observation(PaperAnalysis paper) {
        int total = paper.getQuestions().size();
        long hard = count(paper, "HARD");
        long higherOrder = paper.getQuestions().stream().filter(q -> q.getEffectiveBloomLevel().ordinal() >= 3).count();
        if (total == 0) return "No questions were available for observation.";
        if (hard * 100.0 / total >= 50) return "A large share of questions is classified as hard; review workload and marks alignment.";
        if (higherOrder * 100.0 / total < 20) return "Consider adding more analysis, evaluation, or creation tasks for higher-order coverage.";
        return "The paper includes a mix of cognitive demands; review individual explanations before finalizing.";
    }
    private void drawDistributionCharts(PDDocument document, PDPage page, PaperAnalysis paper) throws IOException {
        try (PDPageContentStream stream = new PDPageContentStream(document, page, AppendMode.APPEND, true, true)) {
            chartHeading(stream, "Difficulty distribution", 55, 377);
            String[] categories = {"Easy", "Medium", "Hard"};
            String[] keys = {"EASY", "MEDIUM", "HARD"};
            java.awt.Color[] colors = {new java.awt.Color(56, 205, 164), new java.awt.Color(245, 174, 80), new java.awt.Color(241, 116, 120)};
            drawBars(stream, categories, new long[]{count(paper, keys[0]), count(paper, keys[1]), count(paper, keys[2])}, colors, 55, 315, 230);
            chartHeading(stream, "Bloom's taxonomy", 325, 377);
            String[] blooms = {"Remember", "Understand", "Apply", "Analyze", "Evaluate", "Create"};
            long[] bloomValues = new long[blooms.length];
            java.awt.Color[] bloomColors = new java.awt.Color[blooms.length];
            for (int i = 0; i < blooms.length; i++) {
                com.paperiq.domain.BloomLevel level = com.paperiq.domain.BloomLevel.values()[i];
                bloomValues[i] = paper.getQuestions().stream().filter(q -> q.getEffectiveBloomLevel() == level).count();
                bloomColors[i] = new java.awt.Color(103, 124, 241);
            }
            drawBars(stream, blooms, bloomValues, bloomColors, 325, 315, 225);
        }
    }
    private void drawBars(PDPageContentStream stream, String[] names, long[] values, java.awt.Color[] colors,
                          float x, float baseline, float width) throws IOException {
        long max = java.util.Arrays.stream(values).max().orElse(0);
        float slot = width / names.length;
        stream.setLineWidth(0.5f);
        stream.setStrokingColor(new java.awt.Color(220, 225, 235));
        stream.moveTo(x, baseline);
        stream.lineTo(x + width, baseline);
        stream.stroke();
        for (int i = 0; i < values.length; i++) {
            float barWidth = Math.min(20, slot * 0.55f);
            float barHeight = max == 0 ? 0 : (float) values[i] / max * 50;
            float barX = x + i * slot + (slot - barWidth) / 2;
            stream.setNonStrokingColor(colors[i]);
            stream.addRect(barX, baseline, barWidth, barHeight);
            stream.fill();
            chartText(stream, Long.toString(values[i]), barX + 5, baseline + barHeight + 4, 7);
            chartText(stream, names[i], x + i * slot, baseline - 12, names.length > 4 ? 6 : 8);
        }
    }
    private void chartHeading(PDPageContentStream stream, String title, float x, float y) throws IOException {
        chartText(stream, title, x, y, 10);
    }
    private void chartText(PDPageContentStream stream, String value, float x, float y, int size) throws IOException {
        stream.beginText();
        stream.setNonStrokingColor(new java.awt.Color(74, 86, 108));
        stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), size);
        stream.newLineAtOffset(x, y);
        stream.showText(value);
        stream.endText();
    }
    private void addBarChart(XSSFDrawing drawing, XSSFSheet sheet, String title, int firstRow, int lastRow,
                             int firstAnchorColumn, int lastAnchorColumn) {
        XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, firstAnchorColumn, 0, lastAnchorColumn, 15);
        XSSFChart chart = drawing.createChart(anchor);
        chart.setTitleText(title);
        chart.setTitleOverlay(false);
        chart.getOrAddLegend().setPosition(LegendPosition.BOTTOM);
        XDDFCategoryAxis categoryAxis = chart.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis valueAxis = chart.createValueAxis(AxisPosition.LEFT);
        valueAxis.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFBarChartData data = (XDDFBarChartData) chart.createData(ChartTypes.BAR, categoryAxis, valueAxis);
        data.setBarDirection(BarDirection.COL);
        XDDFChartData.Series series = data.addSeries(
                XDDFDataSourcesFactory.fromStringCellRange(sheet, new CellRangeAddress(firstRow, lastRow, 0, 0)),
                XDDFDataSourcesFactory.fromNumericCellRange(sheet, new CellRangeAddress(firstRow, lastRow, 1, 1)));
        series.setTitle("Questions", null);
        chart.plot(data);
    }
    private String safe(String value) { return value.replaceAll("[^\\x20-\\x7E]", "?"); }
}
