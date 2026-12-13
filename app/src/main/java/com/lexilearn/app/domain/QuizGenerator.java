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
        return new Pool(words).eligible(format).size();
    }

    public static List<Question> generate(List<Word> words, int count, String format, Random random) {
        validateFormat(format);
        Pool pool = new Pool(words);
        List<Word> eligible = pool.eligible(format);
        if (count < 1 || count > eligible.size()) throw new IllegalArgumentException("invalid_question_count");
        Collections.shuffle(eligible, random);
        // Reserve two different words so a mixed quiz includes both directions whenever possible.
        boolean mixedPair = false;
        if (MIXED.equals(format) && count >= 2) {
            Word forward = null, reverse = null;
            for (Word word : eligible) {
                if (pool.canForward(word) && forward == null) forward = word;
                if (pool.canReverse(word) && reverse == null) reverse = word;
            }
            if (forward != null && forward == reverse) {
                for (Word word : eligible) {
                    if (word != reverse && pool.canForward(word)) { forward = word; break; }
                    if (word != forward && pool.canReverse(word)) { reverse = word; break; }
                }
            }
            if (forward != null && reverse != null && forward != reverse) {
                eligible.remove(forward); eligible.remove(reverse);
                eligible.add(0, reverse); eligible.add(0, forward);
                mixedPair = true;
            }
        }
        List<Question> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Word target = eligible.get(i);
            boolean reverse = VI_EN.equals(format);
            if (MIXED.equals(format)) {
                reverse = mixedPair && i < 2 ? i == 1
                        : !pool.canForward(target) || pool.canReverse(target) && random.nextBoolean();
            }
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
        if (mixedPair) Collections.shuffle(result, random);
        return result;
    }

    private static final class Pool {
        final List<Word> words;
        final Map<String, Integer> english = new HashMap<>(), vietnamese = new HashMap<>();

        Pool(List<Word> words) {
            this.words = words;
            for (Word word : words) {
                String en = key(word.english), vi = key(word.vietnamese);
                english.put(en, english.containsKey(en) ? english.get(en) + 1 : 1);
                vietnamese.put(vi, vietnamese.containsKey(vi) ? vietnamese.get(vi) + 1 : 1);
            }
        }

        boolean canForward(Word word) { return vietnamese.size() >= 4 && english.get(key(word.english)) == 1; }
        boolean canReverse(Word word) { return english.size() >= 4 && vietnamese.get(key(word.vietnamese)) == 1; }

        List<Word> eligible(String format) {
            List<Word> result = new ArrayList<>();
            for (Word word : words) {
                if (EN_VI.equals(format) ? canForward(word) : VI_EN.equals(format) ? canReverse(word)
                        : canForward(word) || canReverse(word)) result.add(word);
            }
            return result;
        }
    }

    private static void validateFormat(String format) {
        if (!EN_VI.equals(format) && !VI_EN.equals(format) && !MIXED.equals(format))
            throw new IllegalArgumentException("invalid_format");
    }
}
