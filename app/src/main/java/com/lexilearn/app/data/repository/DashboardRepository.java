package com.lexilearn.app.data.repository;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.model.Dashboard;
import com.lexilearn.app.model.DashboardOverview;
import com.lexilearn.app.model.Topic;
import com.lexilearn.app.domain.ReviewSchedule;
import com.lexilearn.app.domain.StudyStatistics;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read models for dashboard, home, review, and statistics screens. */
public final class DashboardRepository {
    private final LexiDatabase helper;
    public DashboardRepository(Context context) { helper = LexiDatabase.get(context); }
    public DashboardRepository(LexiDatabase helper) { this.helper = helper; }

    public Dashboard get(long userId) {
        return get(userId, System.currentTimeMillis());
    }

    /** Uses one instant for the local day, due words and streak, including at midnight. */
    public Dashboard get(long userId, long nowMillis) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String name;
        int goal;
        try (Cursor cursor = db.rawQuery("SELECT display_name,daily_goal FROM users WHERE id=?", new String[]{String.valueOf(userId)})) {
            if (!cursor.moveToFirst()) throw new IllegalStateException("User profile is missing");
            name = cursor.getString(0);
            goal = cursor.getInt(1);
        }
        String now = ReviewSchedule.utcTimestamp(nowMillis);
        int total = count(db, "SELECT COUNT(*) FROM vocabulary", null);
        int studied = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND review_count>0", new String[]{String.valueOf(userId)});
        int memorized = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND status='memorized'", new String[]{String.valueOf(userId)});
        int due = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND next_review_at IS NOT NULL AND next_review_at<=?", new String[]{String.valueOf(userId), now});
        String today = ReviewSchedule.localStudyDate(nowMillis);
        int newToday = count(db, "SELECT COUNT(*) FROM (SELECT vocabulary_id,MIN(study_date) first_date FROM study_events WHERE user_id=? AND studied_at<=? GROUP BY vocabulary_id HAVING first_date=?)", new String[]{String.valueOf(userId), now, today});
        int total = count(db, "SELECT COUNT(*) FROM vocabulary", null);
        int studied = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND review_count>0", new String[]{String.valueOf(userId)});
        int memorized = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND status='memorized'", new String[]{String.valueOf(userId)});
        int due = count(db, "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND next_review_at IS NOT NULL AND next_review_at<=?", new String[]{String.valueOf(userId),
                ReviewSchedule.utcTimestamp(ReviewSchedule.endOfLocalDayMillis(System.currentTimeMillis()))});
        String today = ReviewSchedule.localStudyDate(System.currentTimeMillis());
        int newToday = count(db, "SELECT COUNT(*) FROM (SELECT vocabulary_id,MIN(study_date) first_date FROM study_events WHERE user_id=? GROUP BY vocabulary_id HAVING first_date=?)", new String[]{String.valueOf(userId), today});
        int quizzes = count(db, "SELECT COUNT(*) FROM quiz_attempts WHERE user_id=?", new String[]{String.valueOf(userId)});
        int quizCorrect = count(db, "SELECT COALESCE(SUM(correct_count),0) FROM quiz_attempts WHERE user_id=?", new String[]{String.valueOf(userId)});
        int quizQuestions = count(db, "SELECT COALESCE(SUM(total_questions),0) FROM quiz_attempts WHERE user_id=?", new String[]{String.valueOf(userId)});
        List<String> dates = new ArrayList<>();
        try (Cursor cursor = db.rawQuery("SELECT DISTINCT study_date FROM study_events WHERE user_id=? AND studied_at<=?", new String[]{String.valueOf(userId), now})) {
            while (cursor.moveToNext()) dates.add(cursor.getString(0));
        }
        return new Dashboard(name, total, studied, memorized, due, goal, newToday, quizzes,
                quizCorrect, quizQuestions, StudyStatistics.streak(dates, today));
    }

    public DashboardOverview getOverview(long userId) {
        return getOverview(userId, System.currentTimeMillis());
    }

    public DashboardOverview getOverview(long userId, long nowMillis) {
        Dashboard base = get(userId, nowMillis);
        SQLiteDatabase db = helper.getReadableDatabase();
        String now = ReviewSchedule.utcTimestamp(nowMillis);

        boolean reminderEnabled = false;
        String reminderTime = "20:00";
        try (Cursor c = db.rawQuery("SELECT reminder_enabled, reminder_time FROM users WHERE id=?",
                new String[]{String.valueOf(userId)})) {
            if (c.moveToFirst()) {
                reminderEnabled = c.getInt(0) == 1;
                reminderTime = c.getString(1);
            }
        }

        int learning = count(db,
                "SELECT COUNT(*) FROM learning_progress WHERE user_id=? AND status='learning'",
                new String[]{String.valueOf(userId)});
        int fresh = Math.max(0, base.totalWords - learning - base.memorizedWords);

        // Compute Mon..Sun of the current local week from study_events.study_date
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMillis);
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        String[] weekDates = new String[7];
        for (int i = 0; i < 7; i++) {
            weekDates[i] = fmt.format(cal.getTime());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        Map<String, Integer> dayMap = new HashMap<>();
        try (Cursor c = db.rawQuery(
                "SELECT study_date, COUNT(DISTINCT vocabulary_id) FROM study_events WHERE user_id=? AND study_date>=? AND study_date<=? AND studied_at<=? GROUP BY study_date",
                new String[]{String.valueOf(userId), weekDates[0], weekDates[6], now})) {
            while (c.moveToNext()) dayMap.put(c.getString(0), c.getInt(1));
        }
        boolean[] weekStudied = new boolean[7];
        int[] weekCounts = new int[7];
        for (int i = 0; i < 7; i++) {
            Integer v = dayMap.get(weekDates[i]);
            weekCounts[i] = v == null ? 0 : v;
            weekStudied[i] = weekCounts[i] > 0;
        }

        // Daily Goal counts first-time vocabulary, not repeated reviews of the same word.
        Map<String, Integer> newDayMap = new HashMap<>();
        try (Cursor c = db.rawQuery(
                "SELECT first_date, COUNT(*) FROM (SELECT vocabulary_id, MIN(study_date) first_date " +
                        "FROM study_events WHERE user_id=? AND studied_at<=? GROUP BY vocabulary_id) " +
                        "WHERE first_date>=? AND first_date<=? GROUP BY first_date",
                new String[]{String.valueOf(userId), now, weekDates[0], weekDates[6]})) {
            while (c.moveToNext()) newDayMap.put(c.getString(0), c.getInt(1));
        }
        int[] weekNewCounts = new int[7];
        for (int i = 0; i < 7; i++) {
            Integer value = newDayMap.get(weekDates[i]);
            weekNewCounts[i] = value == null ? 0 : value;
        }

        long recentTopicId = -1;
        String recentTopicName = "";
        String recentEnglish = "";
        String recentPhonetic = "";
        String recentVietnamese = "";
        try (Cursor c = db.rawQuery(
                "SELECT t.id, t.name, v.english, v.phonetic, v.vietnamese " +
                        "FROM study_events e " +
                        "JOIN vocabulary v ON v.id=e.vocabulary_id " +
                        "JOIN topics t ON t.id=v.topic_id " +
                        "WHERE e.user_id=? AND e.studied_at<=? ORDER BY e.studied_at DESC, e.id DESC LIMIT 1",
                new String[]{String.valueOf(userId), now})) {
            if (c.moveToFirst()) {
                recentTopicId = c.getLong(0);
                recentTopicName = c.getString(1);
                recentEnglish = c.getString(2);
                recentPhonetic = c.getString(3);
                recentVietnamese = c.getString(4);
            }
        }

        List<Topic> topics = new TopicRepository(helper).list("", userId, "all");
        return new DashboardOverview(base, reminderEnabled, reminderTime, learning, fresh,
                weekStudied, weekCounts, weekNewCounts, recentTopicId, recentTopicName, recentEnglish,
                recentPhonetic, recentVietnamese, topics);
    }

    private static int count(SQLiteDatabase db, String sql, String[] args) {
        try (Cursor cursor = db.rawQuery(sql, args)) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
    }

}
