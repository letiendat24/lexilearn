package com.lexilearn.app.domain;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Builds a quiz from the current vocabulary. Completed questions are persisted as snapshots. */
public final class QuizGenerator {
    public static final String EN_VI = "en_vi", VI_EN = "vi_en", MIXED = "mixed";
    private QuizGenerator() { }

    public static final class Word {
        public final long id;
        public final String english, vietnamese;
        public Word(long id, String english, String vietnamese) {
            this.id = id; this.english = english; this.vietnamese = vietnamese;
        }
    }

    public static final class Question implements Serializable {
        private static final long serialVersionUID = 1L;
        public final long vocabularyId;
        public final String direction, text;
        public final String[] options;
        public final int correct;
        public int selected = -1;
        public Question(long vocabularyId, String direction, String text, String[] options, int correct) {
            this.vocabularyId = vocabularyId; this.direction = direction;
            this.text = text; this.options = options; this.correct = correct;
        }
    }

    private static String key(String value) { return value.trim().toLowerCase(Locale.ROOT); }

    public static int capacity(List<Word> words, String format) {
        validateFormat(format);
        if (words.size() < 4) return 0;
        int distinctMeanings = distinctMeanings(words).size();
        if (EN_VI.equals(format)) return distinctMeanings >= 4 ? words.size() : 0;
        int uniqueMeaningWords = 0;
        Map<String, Integer> frequency = frequencies(words);
        for (Word word : words) if (frequency.get(key(word.vietnamese)) == 1) uniqueMeaningWords++;
        if (VI_EN.equals(format)) return uniqueMeaningWords;
        return distinctMeanings >= 4 ? words.size() : uniqueMeaningWords;
    }

    public static List<Question> generate(List<Word> words, int count, String format, Random random) {
        int max = capacity(words, format);
        if (count < 1 || count > max) throw new IllegalArgumentException("invalid_question_count");
        Map<String, Integer> meaningFrequency = frequencies(words);
        boolean canAskEnglishToVietnamese = distinctMeanings(words).size() >= 4;
        List<Word> eligible = new ArrayList<>();
        for (Word word : words) {
            if (EN_VI.equals(format) || canAskEnglishToVietnamese && MIXED.equals(format)
                    || meaningFrequency.get(key(word.vietnamese)) == 1) eligible.add(word);
        }
        Collections.shuffle(eligible, random);
        List<Question> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Word target = eligible.get(i);
            boolean reverse = VI_EN.equals(format) || (MIXED.equals(format)
                    && (!canAskEnglishToVietnamese ||
                    meaningFrequency.get(key(target.vietnamese)) == 1 && random.nextBoolean()));
            String direction = reverse ? VI_EN : EN_VI;
            String answer = reverse ? target.english : target.vietnamese;
            Set<String> seen = new HashSet<>();
            seen.add(key(answer));
            List<String> distractors = new ArrayList<>();
            List<Word> shuffled = new ArrayList<>(words);
            Collections.shuffle(shuffled, random);
            for (Word other : shuffled) {
                if (other.id == target.id) continue;
                String option = reverse ? other.english : other.vietnamese;
                if (seen.add(key(option))) distractors.add(option);
                if (distractors.size() == 3) break;
            }
            if (distractors.size() != 3) throw new IllegalArgumentException("not_enough_distinct_options");
            List<String> options = new ArrayList<>(distractors);
            options.add(answer);
            Collections.shuffle(options, random);
            String prompt = reverse ? "Từ tiếng Anh nào có nghĩa là \"" + target.vietnamese + "\"?"
                    : "Từ \"" + target.english + "\" có nghĩa là gì?";
            result.add(new Question(target.id, direction, prompt,
                    options.toArray(new String[0]), options.indexOf(answer)));
        }
        return result;
    }

    private static Set<String> distinctMeanings(List<Word> words) {
        Set<String> values = new HashSet<>();
        for (Word word : words) values.add(key(word.vietnamese));
        return values;
    }

    private static Map<String, Integer> frequencies(List<Word> words) {
        Map<String, Integer> counts = new HashMap<>();
        for (Word word : words) {
            String value = key(word.vietnamese);
            counts.put(value, counts.containsKey(value) ? counts.get(value) + 1 : 1);
        }
        return counts;
    }

    private static void validateFormat(String format) {
        if (!EN_VI.equals(format) && !VI_EN.equals(format) && !MIXED.equals(format))
            throw new IllegalArgumentException("invalid_format");
    }
}
