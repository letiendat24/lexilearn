package com.lexilearn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.model.DashboardOverview;
import java.io.File;
import java.util.Calendar;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DashboardInstrumentedTest {
    private Context base;
    private String file;
    private LexiDatabase helper;
    private DashboardRepository dashboard;
    private LearningRepository learning;

    @Before public void openDatabase() {
        base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        file = "dashboard-" + System.nanoTime() + ".db";
        helper = new LexiDatabase(new IsolatedContext(base, file));
        dashboard = new DashboardRepository(helper);
        learning = new LearningRepository(helper);
    }

    @After public void closeDatabase() {
        helper.close();
        base.deleteDatabase(file);
    }

    @Test public void repeatedReviewsKeepActivityWithoutAddingNewWords() {
        long monday = localTime(2026, Calendar.DECEMBER, 7, 10, 0);
        long tuesday = localTime(2026, Calendar.DECEMBER, 8, 10, 0);
        learning.rate(1, 1, "hard", monday);
        learning.rate(1, 1, "remembered", monday + 1000);
        learning.rateOnce(1, 1, "hard", tuesday, "review");
        learning.rate(1, 2, "remembered", tuesday + 1000);
        DashboardOverview result = dashboard.getOverview(1, tuesday + 2000);
        assertArrayEquals(new int[]{1, 2, 0, 0, 0, 0, 0}, result.weekCounts);
        assertArrayEquals(new int[]{1, 1, 0, 0, 0, 0, 0}, result.weekNewCounts);
        assertArrayEquals(new boolean[]{true, true, false, false, false, false, false}, result.weekStudied);
        assertEquals(1, result.dashboard.newWordsToday);
        assertEquals(2, result.dashboard.streak);
        assertEquals(2, result.dashboard.studiedWords);
        assertEquals(1, result.dashboard.memorizedWords);
        assertEquals(1, result.learningWords);
        assertEquals(22, result.newWords);
        assertEquals("thank you", result.recentWordEnglish);
    }

    @Test public void profilesKeepGoalsActivityAndQuizTotalsSeparate() {
        long second = new ProfileRepository(helper).save(0, "Lan", 12, "19:30", true, 1, 3, 7);
        long now = localTime(2026, Calendar.DECEMBER, 9, 12, 0);
        learning.rate(1, 1, "hard", now - 1000);
        learning.rate(second, 2, "remembered", now - 1000);
        learning.rate(second, 3, "remembered", now);
        helper.getWritableDatabase().execSQL("INSERT INTO quiz_attempts " +
                "(user_id,topic_id,topic_name,format,total_questions,correct_count,started_at,completed_at) " +
                "VALUES(?,1,'Giao tiếp','en_vi',6,4,'2026-12-09T00:00:00.000Z','2026-12-09T00:01:00.000Z')",
                new Object[]{second});
        DashboardOverview first = dashboard.getOverview(1, now);
        DashboardOverview other = dashboard.getOverview(second, now);
        assertEquals(1, first.dashboard.newWordsToday);
        assertEquals(0, first.dashboard.quizCount);
        assertEquals(0, first.dashboard.memorizedWords);
        assertEquals(2, other.dashboard.newWordsToday);
        assertEquals(2, other.dashboard.memorizedWords);
        assertEquals(12, other.dashboard.dailyGoal);
        assertEquals("Lan", other.dashboard.displayName);
        assertEquals(1, other.dashboard.quizCount);
        assertEquals(4, other.dashboard.quizCorrect);
        assertEquals(6, other.dashboard.quizQuestions);
        assertTrue(other.reminderEnabled);
        assertEquals("19:30", other.reminderTime);
        assertEquals(1, first.weekNewCounts[2]);
        assertEquals(2, other.weekNewCounts[2]);
    }

    @Test public void reviewingLastWeeksWordKeepsStreakWithoutIncreasingThisWeeksGoal() {
        long sunday = localTime(2026, Calendar.DECEMBER, 6, 10, 0);
        long monday = localTime(2026, Calendar.DECEMBER, 7, 10, 0);
        learning.rate(1, 1, "forgot", sunday);
        learning.rateOnce(1, 1, "remembered", monday, "review");
        DashboardOverview result = dashboard.getOverview(1, monday);
        assertArrayEquals(new int[7], result.weekNewCounts);
        assertArrayEquals(new int[]{1, 0, 0, 0, 0, 0, 0}, result.weekCounts);
        assertEquals(0, result.dashboard.newWordsToday);
        assertEquals(2, result.dashboard.streak);
        assertEquals(1, result.dashboard.studiedWords);
    }

    @Test public void sundayAndMondayUseTheirOwnWeeksAcrossTheYear() {
        long sunday = localTime(2027, Calendar.JANUARY, 3, 12, 0);
        long monday = localTime(2027, Calendar.JANUARY, 4, 12, 0);
        learning.rate(1, 1, "hard", sunday);
        DashboardOverview before = dashboard.getOverview(1, sunday);
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0, 1}, before.weekNewCounts);
        learning.rate(1, 2, "hard", monday);
        DashboardOverview after = dashboard.getOverview(1, monday);
        assertArrayEquals(new int[]{1, 0, 0, 0, 0, 0, 0}, after.weekNewCounts);
        assertEquals(2, after.dashboard.streak);
        assertEquals(1, after.dashboard.newWordsToday);
    }

    @Test public void localMidnightResetsGoalAndKeepsYesterdayStreak() {
        long beforeMidnight = localTime(2026, Calendar.DECEMBER, 8, 23, 59);
        long afterMidnight = localTime(2026, Calendar.DECEMBER, 9, 0, 1);
        learning.rate(1, 1, "forgot", beforeMidnight);
        assertEquals(1, dashboard.get(1, beforeMidnight).newWordsToday);
        DashboardOverview morning = dashboard.getOverview(1, afterMidnight);
        assertEquals(0, morning.dashboard.newWordsToday);
        assertEquals(1, morning.dashboard.streak);
        assertEquals(0, morning.dashboard.dueWords);
        assertEquals(1, dashboard.get(1, localTime(2026, Calendar.DECEMBER, 10, 0, 1)).dueWords);
        assertEquals(0, dashboard.get(1, localTime(2026, Calendar.DECEMBER, 10, 0, 1)).streak);
    }

    @Test public void futureEventsDoNotChangeTodayOrTheRecentWord() {
        long now = localTime(2026, Calendar.DECEMBER, 9, 12, 0);
        learning.rate(1, 1, "hard", now - 1000);
        learning.rate(1, 2, "hard", now + 1000);
        learning.rate(1, 3, "hard", localTime(2026, Calendar.DECEMBER, 10, 12, 0));
        DashboardOverview result = dashboard.getOverview(1, now);
        assertEquals(1, result.dashboard.newWordsToday);
        assertArrayEquals(new int[]{0, 0, 1, 0, 0, 0, 0}, result.weekNewCounts);
        assertEquals("hello", result.recentWordEnglish);
        assertEquals(1, result.dashboard.streak);
    }

    @Test public void emptyLibraryHasZeroTotalsAndNoRecentTopic() {
        helper.getWritableDatabase().execSQL("DELETE FROM vocabulary");
        helper.getWritableDatabase().execSQL("DELETE FROM topics");
        DashboardOverview result = dashboard.getOverview(1);
        assertEquals(0, result.dashboard.totalWords);
        assertEquals(0, result.newWords);
        assertEquals(0, result.dashboard.streak);
        assertEquals(0, result.dashboard.newWordsToday);
        assertEquals(-1, result.recentTopicId);
        assertTrue(result.topics.isEmpty());
        assertArrayEquals(new int[7], result.weekNewCounts);
    }

    private static long localTime(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis();
    }

    private static final class IsolatedContext extends ContextWrapper {
        private final String file;
        IsolatedContext(Context base, String file) { super(base); this.file = file; }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) {
            return super.openOrCreateDatabase(file, mode, factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory,
                                                             DatabaseErrorHandler errorHandler) {
            return super.openOrCreateDatabase(file, mode, factory, errorHandler);
        }
        @Override public File getDatabasePath(String name) { return super.getDatabasePath(file); }
    }
}
