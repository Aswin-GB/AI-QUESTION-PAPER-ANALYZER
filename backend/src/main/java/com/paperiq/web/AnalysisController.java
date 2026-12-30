package com.paperiq.web;

import com.paperiq.service.AnalysisService;
import com.paperiq.service.ReportService;
import com.paperiq.web.AnalysisDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = {"${FRONTEND_ORIGIN:http://localhost:5173}", "http://127.0.0.1:5173"})
public class AnalysisController {
    private final AnalysisService service;
    private final ReportService reports;
    public AnalysisController(AnalysisService service, ReportService reports) { this.service = service; this.reports = reports; }

    @GetMapping("/dashboard") public Dashboard dashboard() { return service.dashboard(); }
    @GetMapping("/analyses") public List<HistoryItem> history(@RequestParam(required = false) String search) { return service.history(search); }
    @GetMapping("/questions") public List<QuestionBankItem> questionBank() { return service.questionBank(); }
    @GetMapping("/analyses/{id}") public AnalysisView get(@PathVariable UUID id) { return service.get(id); }
    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ExtractedQuestions extract(@RequestPart("file") MultipartFile file) { return service.extract(file); }
    @PostMapping("/analyses")
    public AnalysisView create(@Valid @RequestBody CreateRequest request) { return service.create(request); }
    @PatchMapping("/analyses/{id}/questions/{questionId}")
    public AnalysisView review(@PathVariable UUID id, @PathVariable UUID questionId, @RequestBody ReviewRequest request) {
        return service.review(id, questionId, request);
    }
    @DeleteMapping("/analyses/{id}") public Map<String, String> delete(@PathVariable UUID id) {
        service.delete(id); return Map.of("message", "Analysis deleted.");
    }
    @GetMapping("/analyses/{id}/report.pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        return file(reports.pdf(id), "application/pdf", "paperiq-report.pdf");
    }
    @GetMapping("/analyses/{id}/report.xlsx")
    public ResponseEntity<byte[]> excel(@PathVariable UUID id) {
        return file(reports.excel(id), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "paperiq-report.xlsx");
    }
    private ResponseEntity<byte[]> file(byte[] bytes, String type, String name) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .body(bytes);
    }
}
