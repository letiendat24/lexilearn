package com.lexilearn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.data.repository.LearningRepository;
import com.lexilearn.app.data.repository.ProfileRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import com.lexilearn.app.domain.ReviewSchedule;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ReviewProfileInstrumentedTest {
    @Test public void profileCreateTokenReplaysOnceAndKeepsIndependentCreates() {
        Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "profile-token-" + System.nanoTime() + ".db";
        LexiDatabase helper = new LexiDatabase(new IsolatedContext(base, name));
        try {
            ProfileRepository profiles = new ProfileRepository(helper);
            long first = profiles.save(0, "Lan", 10, "20:00", false, 1, 3, 7, "session-one");
            long replay = profiles.save(0, "Lan", 10, "20:00", false, 1, 3, 7, "session-one");
            long second = profiles.save(0, "Lan", 10, "20:00", false, 1, 3, 7, "session-two");
            assertEquals(first, replay);
            assertNotEquals(first, second);
            assertEquals(3, profiles.list().size()); // Includes the seeded learner.
        } finally {
            helper.close();
            base.deleteDatabase(name);
        }
    }

    @Test public void versionThreeProfilesMigrateWithoutLosingData() {
        Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "profile-v3-" + System.nanoTime() + ".db";
        IsolatedContext context = new IsolatedContext(base, name);
        SQLiteDatabase old = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null);
        old.execSQL("CREATE TABLE users(id INTEGER PRIMARY KEY,display_name TEXT NOT NULL,daily_goal INTEGER NOT NULL,reminder_time TEXT NOT NULL,reminder_enabled INTEGER NOT NULL,forgot_days INTEGER NOT NULL,hard_days INTEGER NOT NULL,remembered_days INTEGER NOT NULL)");
        old.execSQL("INSERT INTO users VALUES(4,'Existing',12,'19:30',0,2,4,9)");
        old.setVersion(3);
        old.close();
        LexiDatabase helper = new LexiDatabase(context);
        try {
            SQLiteDatabase upgraded = helper.getWritableDatabase();
            try (Cursor c = upgraded.rawQuery("SELECT id,display_name,forgot_days,create_token FROM users WHERE id=4", null)) {
                assertTrue(c.moveToFirst());
                assertEquals(4, c.getLong(0));
                assertEquals("Existing", c.getString(1));
                assertEquals(2, c.getInt(2));
                assertTrue(c.isNull(3));
            }
            assertEquals(LexiDatabase.VERSION, upgraded.getVersion());
        } finally {
            helper.close();
            base.deleteDatabase(name);
        }
    }

    @Test public void profileProgressIsSeparatedAndReviewUsesCustomInterval() {
        Context base = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "phase5-" + System.nanoTime() + ".db";
        LexiDatabase helper = new LexiDatabase(new IsolatedContext(base, name));
        try {
            ProfileRepository profiles = new ProfileRepository(helper);
            long second = profiles.save(0, "Học viên 2", 12, "19:30", false, 2, 4, 9);
            LearningRepository learning = new LearningRepository(helper);
            long now = 1_767_225_600_000L;
            learning.rateOnce(second, 1, "forgot", now, "review");
            assertEquals(1, learning.due(second, ReviewSchedule.nextReviewMillis(now, 2)).size());
            assertEquals(0, learning.due(1, ReviewSchedule.nextReviewMillis(now, 2)).size());
            assertEquals(1, new DashboardRepository(helper).get(second).studiedWords);
            assertEquals(0, new DashboardRepository(helper).get(1).studiedWords);
            try (Cursor c = helper.getReadableDatabase().rawQuery(
                    "SELECT event_type,next_review_at FROM study_events e JOIN learning_progress p " +
                    "ON p.user_id=e.user_id AND p.vocabulary_id=e.vocabulary_id WHERE e.user_id=?",
                    new String[]{String.valueOf(second)})) {
                assertTrue(c.moveToFirst());
                assertEquals("review", c.getString(0));
                assertEquals(ReviewSchedule.utcTimestamp(ReviewSchedule.nextReviewMillis(now, 2)), c.getString(1));
            }
            // A review session keeps its original card IDs while its due query changes after rating.
            long reviewAt = ReviewSchedule.nextReviewMillis(now, 2);
            learning.rateOnce(second, 2, "forgot", now, "flashcard");
            assertEquals(2, learning.due(second, reviewAt).size());
            long firstCardId = learning.due(second, reviewAt).get(0).id;
            learning.rateOnce(second, firstCardId, "hard", reviewAt, "review");
            assertEquals(1, learning.due(second, reviewAt).size());
            assertNotNull(new VocabularyRepository(helper).get(firstCardId, second));
        } finally {
            helper.close();
            base.deleteDatabase(name);
        }
    }

    private static final class IsolatedContext extends ContextWrapper {
        private final String file;
        IsolatedContext(Context base, String file) { super(base); this.file = file; }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) {
            return super.openOrCreateDatabase(file, mode, factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory,
                                                              DatabaseErrorHandler handler) {
            return super.openOrCreateDatabase(file, mode, factory, handler);
        }
        @Override public File getDatabasePath(String name) { return super.getDatabasePath(file); }
    }
}
