package com.paperiq.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "question_papers")
public class PaperAnalysis {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false)
    private String paperName;
    @Column(nullable = false)
    private String subject;
    @Column(nullable = false)
    private Instant analyzedAt;
    @OneToMany(mappedBy = "analysis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("questionNumber ASC")
    private List<Question> questions = new ArrayList<>();

    protected PaperAnalysis() {}
    public PaperAnalysis(String paperName, String subject) {
        this.paperName = paperName;
        this.subject = subject == null || subject.isBlank() ? "General" : subject.trim();
        this.analyzedAt = Instant.now();
    }
    public void addQuestion(Question question) {
        question.attachTo(this);
        questions.add(question);
    }
    public UUID getId() { return id; }
    public String getPaperName() { return paperName; }
    public String getSubject() { return subject; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public List<Question> getQuestions() { return List.copyOf(questions); }
}
