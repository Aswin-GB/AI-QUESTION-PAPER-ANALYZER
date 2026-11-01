package com.paperiq.domain;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "questions")
public class Question {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_id")
    private PaperAnalysis analysis;
    @Column(nullable = false, length = 4000)
    private String text;
    private Integer questionNumber;
    private Double marks;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BloomLevel bloomLevel;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;
    private int complexityScore;
    @Column(length = 1000)
    private String explanation;
    private boolean reviewRecommended;
    @Enumerated(EnumType.STRING)
    private BloomLevel reviewedBloomLevel;
    @Enumerated(EnumType.STRING)
    private Difficulty reviewedDifficulty;

    protected Question() {}

    public Question(String text, int questionNumber, Double marks, BloomLevel bloomLevel,
                    Difficulty difficulty, int complexityScore, String explanation, boolean reviewRecommended) {
        this.text = text;
        this.questionNumber = questionNumber;
        this.marks = marks;
        this.bloomLevel = bloomLevel;
        this.difficulty = difficulty;
        this.complexityScore = complexityScore;
        this.explanation = explanation;
        this.reviewRecommended = reviewRecommended;
    }

    void attachTo(PaperAnalysis parent) { this.analysis = parent; }
    public UUID getId() { return id; }
    public String getText() { return text; }
    public int getQuestionNumber() { return questionNumber; }
    public Double getMarks() { return marks; }
    public BloomLevel getBloomLevel() { return bloomLevel; }
    public Difficulty getDifficulty() { return difficulty; }
    public int getComplexityScore() { return complexityScore; }
    public String getExplanation() { return explanation; }
    public boolean isReviewRecommended() { return reviewRecommended; }
    public BloomLevel getReviewedBloomLevel() { return reviewedBloomLevel; }
    public Difficulty getReviewedDifficulty() { return reviewedDifficulty; }
    public BloomLevel getEffectiveBloomLevel() { return reviewedBloomLevel == null ? bloomLevel : reviewedBloomLevel; }
    public Difficulty getEffectiveDifficulty() { return reviewedDifficulty == null ? difficulty : reviewedDifficulty; }

    public void review(BloomLevel bloom, Difficulty difficulty) {
        this.reviewedBloomLevel = bloom;
        this.reviewedDifficulty = difficulty;
        this.reviewRecommended = false;
    }
}
