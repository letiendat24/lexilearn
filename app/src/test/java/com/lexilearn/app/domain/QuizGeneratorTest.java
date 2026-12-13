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

    @Test public void mixedIncludesBothDirectionsEvenForTwoQuestions() {
        for (int seed = 0; seed < 100; seed++) {
            Set<String> directions = new HashSet<>();
            for (QuizGenerator.Question question : QuizGenerator.generate(words(), 2, QuizGenerator.MIXED, new Random(seed)))
                directions.add(question.direction);
            assertEquals(new HashSet<>(Arrays.asList(QuizGenerator.EN_VI, QuizGenerator.VI_EN)), directions);
        }
    }

    @Test public void mixedReservesTheOnlyUnambiguousReverseQuestion() {
        List<QuizGenerator.Word> values = Arrays.asList(
                new QuizGenerator.Word(1,"a","same"), new QuizGenerator.Word(2,"b","same"),
                new QuizGenerator.Word(3,"c","other"), new QuizGenerator.Word(4,"d","other"),
                new QuizGenerator.Word(5,"e","third"), new QuizGenerator.Word(6,"f","third"),
                new QuizGenerator.Word(7,"g","unique"));
        for (int seed = 0; seed < 100; seed++) {
            List<QuizGenerator.Question> questions = QuizGenerator.generate(values, 2, QuizGenerator.MIXED, new Random(seed));
            assertNotEquals(questions.get(0).vocabularyId, questions.get(1).vocabularyId);
            assertNotEquals(questions.get(0).direction, questions.get(1).direction);
            for (QuizGenerator.Question question : questions)
                if (QuizGenerator.VI_EN.equals(question.direction)) assertEquals(7, question.vocabularyId);
        }
    }

    @Test public void mixedUsesAvailableDirectionWhenAllMeaningsAreAmbiguous() {
        List<QuizGenerator.Word> values = new ArrayList<>(words());
        for (QuizGenerator.Word word : words()) values.add(new QuizGenerator.Word(word.id + 6, word.english + "-2", word.vietnamese));
        assertEquals(0, QuizGenerator.capacity(values, QuizGenerator.VI_EN));
        for (QuizGenerator.Question question : QuizGenerator.generate(values, 12, QuizGenerator.MIXED, new Random(9)))
            assertEquals(QuizGenerator.EN_VI, question.direction);
    }

    @Test public void repeatedEnglishCannotCreateAmbiguousPromptsOrInsufficientReverseOptions() {
        List<QuizGenerator.Word> values = Arrays.asList(
                new QuizGenerator.Word(1," Same ","one"), new QuizGenerator.Word(2,"same","two"),
                new QuizGenerator.Word(3,"SAME","three"), new QuizGenerator.Word(4,"other","four"));
        assertEquals(1, QuizGenerator.capacity(values, QuizGenerator.EN_VI));
        assertEquals(0, QuizGenerator.capacity(values, QuizGenerator.VI_EN));
        QuizGenerator.Question question = QuizGenerator.generate(values, 1, QuizGenerator.MIXED, new Random(1)).get(0);
        assertEquals(4, question.vocabularyId);
        assertEquals(QuizGenerator.EN_VI, question.direction);
    }

    @Test public void everyAllowedCountCanBeGeneratedWithNormalizedDistinctOptions() {
        List<QuizGenerator.Word> values = new ArrayList<>(words());
        values.add(new QuizGenerator.Word(7," ONE "," another "));
        values.add(new QuizGenerator.Word(8,"eight"," MỘT "));
        for (String format : Arrays.asList(QuizGenerator.EN_VI, QuizGenerator.VI_EN, QuizGenerator.MIXED)) {
            for (int count = 1; count <= QuizGenerator.capacity(values, format); count++) {
                List<QuizGenerator.Question> generated = QuizGenerator.generate(values, count, format, new Random(count));
                assertEquals(count, generated.size());
                Set<Long> asked = new HashSet<>();
                for (QuizGenerator.Question question : generated) {
                    assertTrue(asked.add(question.vocabularyId));
                    Set<String> options = new HashSet<>();
                    for (String option : question.options) options.add(option.trim().toLowerCase(java.util.Locale.ROOT));
                    assertEquals(4, options.size());
                }
            }
        }
    }
}
