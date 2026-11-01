package com.paperiq.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestionTextParserTest {
    private final QuestionTextParser parser = new QuestionTextParser();

    @Test
    void splitsNumberedQuestionPaper() {
        var questions = parser.split("1. Define inheritance. [2 marks]\n2) Explain polymorphism with an example. [5 marks]");
        assertEquals(2, questions.size());
        assertTrue(questions.get(0).startsWith("Define inheritance"));
        assertTrue(questions.get(1).contains("Explain polymorphism"));
    }

    @Test
    void returnsNoQuestionsForBlankDocument() {
        assertTrue(parser.split(" \n ").isEmpty());
    }

    @Test
    void retainsUnnumberedQuestionAsManualPrompt() {
        assertEquals(1, parser.split("Describe the process of inheritance in Java?").size());
    }
}
