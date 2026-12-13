package com.lexilearn.app.data.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.domain.ReviewSchedule;
import com.lexilearn.app.model.QuizAttempt;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Saves completed attempts atomically; snapshots remain readable after source edits/deletes. */
public final class QuizRepository {
    private final LexiDatabase helper;
    public QuizRepository(Context context) { helper = LexiDatabase.get(context); }
    public QuizRepository(LexiDatabase helper) { this.helper = helper; }

    public long save(long userId, long topicId, String topicName, String format, String clientToken,
                     List<QuizGenerator.Question> questions, long startedMillis, long completedMillis) {
        if (questions == null || questions.isEmpty() || completedMillis < startedMillis
                || clientToken == null || clientToken.trim().isEmpty())
            throw new IllegalArgumentException("invalid_attempt");
        String started = ReviewSchedule.utcTimestamp(startedMillis);
        String completed = ReviewSchedule.utcTimestamp(completedMillis);
        int correct = 0;
        Set<Long> asked = new HashSet<>();
        for (QuizGenerator.Question question : questions) {
            if (question.options.length != 4 || question.correct < 0 || question.correct > 3
                    || question.selected < 0 || question.selected > 3 || !asked.add(question.vocabularyId))
                throw new IllegalArgumentException("invalid_answer");
            Set<String> options = new HashSet<>();
            for (String option : question.options) options.add(option.trim().toLowerCase(java.util.Locale.ROOT));
            if (options.size() != 4) throw new IllegalArgumentException("duplicate_options");
            if (question.selected == question.correct) correct++;
        }
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            // A stable per-session token makes a replay idempotent while distinct sessions remain independent.
            try (Cursor existing = db.rawQuery("SELECT id FROM quiz_attempts WHERE user_id=? AND client_token=?",
                    new String[]{String.valueOf(userId), clientToken})) {
                if (existing.moveToFirst()) {
                    long id = existing.getLong(0);
                    db.setTransactionSuccessful();
                    return id;
                }
            }
            ContentValues attempt = new ContentValues();
            attempt.put("user_id", userId);
            attempt.put("topic_name", topicName);
            attempt.put("format", format);
            attempt.put("total_questions", questions.size());
            attempt.put("correct_count", correct);
            attempt.put("started_at", started);
            attempt.put("completed_at", completed);
            attempt.put("client_token", clientToken);
            if (exists(db,"topics",topicId)) attempt.put("topic_id",topicId);
            else attempt.putNull("topic_id");
            long attemptId = db.insertOrThrow("quiz_attempts", null, attempt);
            for (int i = 0; i < questions.size(); i++) {
                QuizGenerator.Question question = questions.get(i);
                ContentValues answer = new ContentValues();
                answer.put("attempt_id", attemptId);
                if (exists(db,"vocabulary",question.vocabularyId)) answer.put("vocabulary_id",question.vocabularyId);
                else answer.putNull("vocabulary_id");
                answer.put("question_order", i);
                answer.put("question_text", question.text);
                answer.put("option_a",question.options[0]); answer.put("option_b",question.options[1]);
                answer.put("option_c",question.options[2]); answer.put("option_d",question.options[3]);
                answer.put("selected_option", letter(question.selected));
                answer.put("correct_option", letter(question.correct));
                db.insertOrThrow("quiz_answers",null,answer);
            }
            db.setTransactionSuccessful();
            return attemptId;
        } finally { db.endTransaction(); }
    }

    public List<QuizAttempt> history(long userId) {
        List<QuizAttempt> result = new ArrayList<>();
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT id,topic_name,format,total_questions,correct_count,started_at,completed_at FROM quiz_attempts WHERE user_id=? ORDER BY completed_at DESC,id DESC",
                new String[]{String.valueOf(userId)})) {
            while (cursor.moveToNext()) result.add(new QuizAttempt(cursor.getLong(0),cursor.getString(1),
                    cursor.getString(2),cursor.getInt(3),cursor.getInt(4),cursor.getString(5),cursor.getString(6)));
        }
        return result;
    }

    /** Foreign-key cascade removes the saved answers in the same atomic DELETE statement. */
    public boolean delete(long attemptId, long userId) {
        if (attemptId < 1 || userId < 1) throw new IllegalArgumentException("invalid_attempt");
        return helper.getWritableDatabase().delete("quiz_attempts", "id=? AND user_id=?",
                new String[]{String.valueOf(attemptId), String.valueOf(userId)}) > 0;
    }

    /** Clears every topic for one profile; the history UI's topic filter does not restrict this. */
    public int deleteAll(long userId) {
        if (userId < 1) throw new IllegalArgumentException("invalid_user");
        return helper.getWritableDatabase().delete("quiz_attempts", "user_id=?",
                new String[]{String.valueOf(userId)});
    }

    public QuizAttempt attempt(long id, long userId) {
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(
                "SELECT id,topic_name,format,total_questions,correct_count,started_at,completed_at FROM quiz_attempts WHERE id=? AND user_id=?",
                new String[]{String.valueOf(id),String.valueOf(userId)})) {
            if (!cursor.moveToFirst()) return null;
            return new QuizAttempt(cursor.getLong(0),cursor.getString(1),cursor.getString(2),
                    cursor.getInt(3),cursor.getInt(4),cursor.getString(5),cursor.getString(6));
        }
    }

    public List<QuizGenerator.Question> answers(long attemptId, long userId) {
        List<QuizGenerator.Question> result = new ArrayList<>();
        String sql = "SELECT a.vocabulary_id,a.question_text,a.option_a,a.option_b,a.option_c,a.option_d,"+
                "a.selected_option,a.correct_option FROM quiz_answers a JOIN quiz_attempts t ON t.id=a.attempt_id "+
                "WHERE a.attempt_id=? AND t.user_id=? ORDER BY a.question_order";
        try (Cursor cursor = helper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(attemptId),String.valueOf(userId)})) {
            while (cursor.moveToNext()) {
                QuizGenerator.Question question = new QuizGenerator.Question(cursor.isNull(0) ? -1 : cursor.getLong(0),
                        "",cursor.getString(1),new String[]{cursor.getString(2),cursor.getString(3),cursor.getString(4),cursor.getString(5)},
                        index(cursor.getString(7)));
                question.selected = index(cursor.getString(6));
                result.add(question);
            }
        }
        return result;
    }

    private static boolean exists(SQLiteDatabase db, String table, long id) {
        try (Cursor cursor = db.rawQuery("SELECT 1 FROM " + table + " WHERE id=?",
                new String[]{String.valueOf(id)})) { return cursor.moveToFirst(); }
    }
    private static String letter(int index) { return String.valueOf((char)('A' + index)); }
    private static int index(String option) { return option.charAt(0) - 'A'; }
}
