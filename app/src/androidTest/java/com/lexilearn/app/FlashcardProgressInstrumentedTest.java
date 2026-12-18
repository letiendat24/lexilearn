package com.lexilearn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.data.repository.LearningRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FlashcardProgressInstrumentedTest {
    @Test public void ratingUpdatesProgressAndEventAtomically() {
        Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "lexi-flash-test-" + System.nanoTime() + ".db";
        Context isolated = new IsolatedContext(base, name);
        LexiDatabase helper = new LexiDatabase(isolated);
        try {
            LearningRepository repository = new LearningRepository(helper);
            long now = 1_767_225_600_000L;
            repository.rate(1, 1, "hard", now);
            SQLiteDatabase db = helper.getReadableDatabase();
            assertEquals("learning", singleString(db, "SELECT status FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            assertEquals("2026-01-04T00:00:00.000Z", singleString(db, "SELECT next_review_at FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM study_events WHERE user_id=1 AND vocabulary_id=1 AND rating='hard'"));
            repository.rate(1, 1, "remembered", now);
            assertEquals("memorized", singleString(db, "SELECT status FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            assertEquals(2, count(db, "SELECT review_count FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            assertEquals(2, count(db, "SELECT COUNT(*) FROM study_events WHERE user_id=1 AND vocabulary_id=1"));
            assertFalse(repository.rateOnce(1, 1, "remembered", now));
            assertEquals(2, count(db, "SELECT review_count FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            assertEquals(2, count(db, "SELECT COUNT(*) FROM study_events WHERE user_id=1 AND vocabulary_id=1"));
            try { repository.rate(1, -999, "forgot", now); fail("Expected foreign-key rejection"); }
            catch (android.database.sqlite.SQLiteConstraintException expected) { /* rollback */ }
            assertEquals(2, count(db, "SELECT COUNT(*) FROM study_events"));
            // Hard -> Remembered starts a streak (7 days); a second Remembered doubles it (14 days); Forgot resets it.
            assertEquals("2026-01-08T00:00:00.000Z", singleString(db, "SELECT next_review_at FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            repository.rate(1, 1, "remembered", now + 1);
            assertEquals("2026-01-15T00:00:00.001Z", singleString(db, "SELECT next_review_at FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
            repository.rate(1, 1, "forgot", now + 2);
            repository.rate(1, 1, "remembered", now + 3);
            assertEquals("2026-01-08T00:00:00.003Z", singleString(db, "SELECT next_review_at FROM learning_progress WHERE user_id=1 AND vocabulary_id=1"));
        } finally {
            helper.close();
            base.deleteDatabase(name);
        }
    }

    private static int count(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) { assertTrue(c.moveToFirst()); return c.getInt(0); }
    }
    private static String singleString(SQLiteDatabase db, String sql) {
        try (Cursor c = db.rawQuery(sql, null)) { assertTrue(c.moveToFirst()); return c.getString(0); }
    }
    private static final class IsolatedContext extends ContextWrapper {
        private final String name;
        IsolatedContext(Context base, String name) { super(base); this.name = name; }
        @Override public SQLiteDatabase openOrCreateDatabase(String n, int mode, SQLiteDatabase.CursorFactory f) {
            return super.openOrCreateDatabase(name, mode, f);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String n, int mode, SQLiteDatabase.CursorFactory f, DatabaseErrorHandler e) {
            return super.openOrCreateDatabase(name, mode, f, e);
        }
        @Override public File getDatabasePath(String n) { return super.getDatabasePath(name); }
    }
}
