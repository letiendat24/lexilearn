package com.lexilearn.app.data.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.domain.ReviewSchedule;
import com.lexilearn.app.model.Vocabulary;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persists one flashcard rating and its activity event atomically. */
public final class LearningRepository {
    private final LexiDatabase helper;
    public LearningRepository(Context context) { helper = LexiDatabase.get(context); }
    public LearningRepository(LexiDatabase helper) { this.helper = helper; }

    public void rate(long userId, long vocabularyId, String rating, long nowMillis) {
        rateOnce(userId, vocabularyId, rating, nowMillis);
    }

    /** Idempotent with respect to one rating operation, including after Activity recreation. */
    public boolean rateOnce(long userId, long vocabularyId, String rating, long nowMillis) {
        return rateOnce(userId, vocabularyId, rating, nowMillis, "flashcard");
    }

    public boolean rateOnce(long userId, long vocabularyId, String rating, long nowMillis, String eventType) {
        if (!"flashcard".equals(eventType) && !"review".equals(eventType))
            throw new IllegalArgumentException("invalid_event_type");
        String status = ReviewSchedule.status(rating);
        String reviewedAt = ReviewSchedule.utcTimestamp(nowMillis);
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            int interval;
            try (Cursor settings = db.rawQuery("SELECT forgot_days,hard_days,remembered_days FROM users WHERE id=?",
                    new String[]{String.valueOf(userId)})) {
                if (!settings.moveToFirst()) throw new IllegalArgumentException("missing_profile");
                interval = ReviewSchedule.intervalDays(rating, settings.getInt(0), settings.getInt(1), settings.getInt(2),
                        rememberedStreak(db, userId, vocabularyId));
            }
            String nextAt = ReviewSchedule.utcTimestamp(ReviewSchedule.nextReviewMillis(nowMillis, interval));
            try (Cursor cursor = db.rawQuery("SELECT 1 FROM study_events WHERE user_id=? AND vocabulary_id=? AND rating=? AND studied_at=? AND event_type=? LIMIT 1",
                    new String[]{String.valueOf(userId), String.valueOf(vocabularyId), rating, reviewedAt, eventType})) {
                if (cursor.moveToFirst()) return false;
            }
            int oldCount = 0;
            boolean exists = false;
            try (Cursor cursor = db.rawQuery("SELECT review_count FROM learning_progress WHERE user_id=? AND vocabulary_id=?",
                    new String[]{String.valueOf(userId), String.valueOf(vocabularyId)})) {
                if (cursor.moveToFirst()) { oldCount = cursor.getInt(0); exists = true; }
            }
            ContentValues progress = new ContentValues();
            progress.put("user_id", userId);
            progress.put("vocabulary_id", vocabularyId);
            progress.put("status", status);
            progress.put("review_count", oldCount + 1);
            progress.put("last_reviewed_at", reviewedAt);
            progress.put("next_review_at", nextAt);
            if (exists) {
                if (db.update("learning_progress", progress, "user_id=? AND vocabulary_id=?",
                        new String[]{String.valueOf(userId), String.valueOf(vocabularyId)}) != 1)
                    throw new IllegalStateException("progress_update_failed");
            } else {
                db.insertOrThrow("learning_progress", null, progress);
            }

            ContentValues event = new ContentValues();
            event.put("user_id", userId);
            event.put("vocabulary_id", vocabularyId);
            event.put("event_type", eventType);
            event.put("rating", rating);
            event.put("studied_at", reviewedAt);
            event.put("study_date", ReviewSchedule.localStudyDate(nowMillis));
            db.insertOrThrow("study_events", null, event);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /** Words whose next review is at or before {@code cutoffMillis}: least-known first, then most overdue. */
    public List<Vocabulary> due(long userId, long cutoffMillis) {
        List<Vocabulary> result = new ArrayList<>();
        String sql = "SELECT v.id,v.topic_id,v.english,v.vietnamese,v.phonetic,v.example,v.translation,p.status " +
                "FROM learning_progress p JOIN vocabulary v ON v.id=p.vocabulary_id " +
                "WHERE p.user_id=? AND p.next_review_at IS NOT NULL AND p.next_review_at<=? " +
                "ORDER BY CASE p.status WHEN 'new' THEN 0 WHEN 'learning' THEN 1 ELSE 2 END,p.next_review_at,v.english";
        try (Cursor c = helper.getReadableDatabase().rawQuery(sql,
                new String[]{String.valueOf(userId), ReviewSchedule.utcTimestamp(cutoffMillis)})) {
            while (c.moveToNext()) result.add(new Vocabulary(c.getLong(0), c.getLong(1), c.getString(2),
                    c.getString(3), c.getString(4), c.getString(5), c.getString(6), c.getString(7)));
        }
        return result;
    }

    /** Words due any time today (device-local day), so a word rated yesterday evening is offered this morning. */
    public List<Vocabulary> dueToday(long userId, long nowMillis) {
        return due(userId, ReviewSchedule.endOfLocalDayMillis(nowMillis));
    }

    /** Current REMEMBERED streak of each given word, so the UI can preview the next interval. */
    public Map<Long, Integer> rememberedStreaks(long userId, List<Vocabulary> words) {
        Map<Long, Integer> result = new HashMap<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        for (Vocabulary word : words)
            if (!result.containsKey(word.id)) result.put(word.id, rememberedStreak(db, userId, word.id));
        return result;
    }

    private static int rememberedStreak(SQLiteDatabase db, long userId, long vocabularyId) {
        int streak = 0;
        try (Cursor c = db.rawQuery("SELECT rating FROM study_events WHERE user_id=? AND vocabulary_id=? AND rating IS NOT NULL " +
                        "ORDER BY studied_at DESC,id DESC",
                new String[]{String.valueOf(userId), String.valueOf(vocabularyId)})) {
            while (c.moveToNext() && ReviewSchedule.REMEMBERED.equals(c.getString(0))) streak++;
        }
        return streak;
    }
}
