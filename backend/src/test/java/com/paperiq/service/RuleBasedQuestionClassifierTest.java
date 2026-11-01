package com.paperiq.service;

import com.paperiq.domain.BloomLevel;
import com.paperiq.domain.Difficulty;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RuleBasedQuestionClassifierTest {
    private final RuleBasedQuestionClassifier classifier = new RuleBasedQuestionClassifier();

    @Test
    void classifiesRecallAsEasyAndRecordsExplanation() {
        var result = classifier.classify("Define inheritance in Java.", 1);
        assertEquals(BloomLevel.REMEMBER, result.getBloomLevel());
        assertEquals(Difficulty.EASY, result.getDifficulty());
        assertFalse(result.getExplanation().isBlank());
    }

    @Test
    void considersApplicationAndMarksForMediumDifficulty() {
        var result = classifier.classify("Write a Java program using inheritance. [5 marks]", 1);
        assertEquals(BloomLevel.APPLY, result.getBloomLevel());
        assertEquals(Difficulty.MEDIUM, result.getDifficulty());
        assertEquals(5.0, result.getMarks());
    }

    @Test
    void classifiesDesignPromptAsHard() {
        var result = classifier.classify("Design an OOP application using inheritance, abstraction and polymorphism.", 1);
        assertEquals(BloomLevel.CREATE, result.getBloomLevel());
        assertEquals(Difficulty.HARD, result.getDifficulty());
    }

    @Test
    void flagsIncompletePromptForTeacherReview() {
        assertTrue(classifier.classify("Explain", 1).isReviewRecommended());
    }
}
