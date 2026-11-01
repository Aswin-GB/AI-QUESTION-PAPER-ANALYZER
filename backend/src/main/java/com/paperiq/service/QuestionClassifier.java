package com.paperiq.service;

import com.paperiq.domain.BloomLevel;
import com.paperiq.domain.Difficulty;
import com.paperiq.domain.Question;
import java.util.List;

public interface QuestionClassifier {
    Question classify(String text, int questionNumber);
    List<Question> classifyAll(List<String> questions);
}
