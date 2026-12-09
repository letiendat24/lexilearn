package com.lexilearn.app.domain;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import static org.junit.Assert.*;

public class QuizGeneratorTest {
    private static List<QuizGenerator.Word> words() {
        return Arrays.asList(new QuizGenerator.Word(1,"one","một"), new QuizGenerator.Word(2,"two","hai"),
                new QuizGenerator.Word(3,"three","ba"), new QuizGenerator.Word(4,"four","bốn"),
                new QuizGenerator.Word(5,"five","năm"), new QuizGenerator.Word(6,"six","sáu"));
    }

    @Test public void everyFormatHasFourDistinctOptionsAndOneCorrectAnswer() {
        for (String format : Arrays.asList(QuizGenerator.EN_VI, QuizGenerator.VI_EN, QuizGenerator.MIXED)) {
            List<QuizGenerator.Question> result = QuizGenerator.generate(words(), 6, format, new Random(17));
            Set<Long> asked = new HashSet<>();
            for (QuizGenerator.Question question : result) {
                assertTrue(asked.add(question.vocabularyId));
                assertEquals(4, question.options.length);
                assertEquals(4, new HashSet<>(Arrays.asList(question.options)).size());
                assertTrue(question.correct >= 0 && question.correct < 4);
                QuizGenerator.Word source = words().get((int) question.vocabularyId - 1);
                assertEquals(QuizGenerator.VI_EN.equals(question.direction) ? source.english : source.vietnamese,
                        question.options[question.correct]);
            }
        }
    }

    @Test public void reverseSkipsAmbiguousMeanings() {
        List<QuizGenerator.Word> values = new ArrayList<>(words());
        values.add(new QuizGenerator.Word(7, "single", "một"));
        assertEquals(5, QuizGenerator.capacity(values, QuizGenerator.VI_EN));
        for (QuizGenerator.Question question : QuizGenerator.generate(values, 5, QuizGenerator.VI_EN, new Random(1)))
            assertNotEquals(1, question.vocabularyId);
    }

    @Test public void reverseCanAskOneUniqueMeaningWithOtherEnglishDistractors() {
        List<QuizGenerator.Word> values = Arrays.asList(
                new QuizGenerator.Word(1,"one","unique"),new QuizGenerator.Word(2,"two","same"),
                new QuizGenerator.Word(3,"three","same"),new QuizGenerator.Word(4,"four","same"));
        assertEquals(1,QuizGenerator.capacity(values,QuizGenerator.VI_EN));
        QuizGenerator.Question question=QuizGenerator.generate(values,1,QuizGenerator.VI_EN,new Random(3)).get(0);
        assertEquals(1,question.vocabularyId);
        assertEquals(4,new HashSet<>(Arrays.asList(question.options)).size());
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsTooManyQuestions() {
        QuizGenerator.generate(words(), 7, QuizGenerator.EN_VI, new Random(1));
    }

    @Test public void insufficientDistinctMeaningsDisablesQuiz() {
        List<QuizGenerator.Word> values = Arrays.asList(
                new QuizGenerator.Word(1,"a","same"), new QuizGenerator.Word(2,"b","same"),
                new QuizGenerator.Word(3,"c","same"), new QuizGenerator.Word(4,"d","other"));
        assertEquals(0, QuizGenerator.capacity(values, QuizGenerator.EN_VI));
    }
}
