package com.lexilearn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.data.db.LexiDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DatabaseInstrumentedTest {
    @Test public void seedRunsOnlyAtCreationAndDeletePoliciesHold() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String isolatedName = "lexilearn-test-" + System.nanoTime() + ".db";
        Context isolatedContext = new IsolatedDatabaseContext(context, isolatedName);
        LexiDatabase helper = null;
        try {
            helper = new LexiDatabase(isolatedContext);
            SQLiteDatabase db = helper.getWritableDatabase();
            assertEquals(4, count(db, "SELECT COUNT(*) FROM topics"));
            assertEquals(24, count(db, "SELECT COUNT(*) FROM vocabulary"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM users"));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM (SELECT topic_id FROM vocabulary GROUP BY topic_id HAVING COUNT(*) < 4)"));
            assertEquals(1, count(db, "PRAGMA foreign_keys"));

            helper.close();
            helper = new LexiDatabase(isolatedContext);
            db = helper.getWritableDatabase();
            assertEquals(4, count(db, "SELECT COUNT(*) FROM topics"));
            assertEquals(24, count(db, "SELECT COUNT(*) FROM vocabulary"));

            db.execSQL("INSERT INTO learning_progress(user_id,vocabulary_id,status) VALUES(1,1,'learning')");
            db.execSQL("INSERT INTO study_events(user_id,vocabulary_id,event_type,rating,studied_at,study_date) VALUES(1,1,'flashcard','hard','2026-01-01T00:00:00Z','2026-01-01')");
            db.execSQL("INSERT INTO quiz_attempts(user_id,topic_id,topic_name,format,total_questions,correct_count,started_at,completed_at) VALUES(1,1,'Giao tiếp hằng ngày','en_vi',1,1,'2026-01-01T00:00:00Z','2026-01-01T00:01:00Z')");
            db.execSQL("INSERT INTO quiz_answers(attempt_id,vocabulary_id,question_order,question_text,option_a,option_b,option_c,option_d,selected_option,correct_option) VALUES(1,1,0,'hello','xin chào','cảm ơn','bạn bè','gia đình','A','A')");

            try {
                db.execSQL("DELETE FROM topics WHERE id=1");
                fail("A topic with vocabulary must be restricted");
            } catch (SQLiteConstraintException expected) { /* FK RESTRICT */ }

            db.execSQL("DELETE FROM vocabulary WHERE id=1");
            assertEquals(0, count(db, "SELECT COUNT(*) FROM learning_progress WHERE vocabulary_id=1"));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM study_events WHERE vocabulary_id=1"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM quiz_answers WHERE attempt_id=1 AND vocabulary_id IS NULL"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM quiz_attempts WHERE id=1"));

            db.execSQL("DELETE FROM vocabulary WHERE topic_id=1");
            db.execSQL("DELETE FROM topics WHERE id=1");
            assertEquals(1, count(db, "SELECT COUNT(*) FROM quiz_attempts WHERE id=1 AND topic_id IS NULL"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM quiz_answers WHERE attempt_id=1 AND question_text='hello'"));
            assertTrue(db.isDatabaseIntegrityOk());
        } finally {
            if (helper != null) helper.close();
            context.deleteDatabase(isolatedName);
        }
    }

    private static int count(SQLiteDatabase db, String sql) {
        try (Cursor cursor = db.rawQuery(sql, null)) {
            assertTrue(cursor.moveToFirst());
            return cursor.getInt(0);
        }
    }

    /** Routes the helper's fixed production name to a unique test file. */
    private static final class IsolatedDatabaseContext extends ContextWrapper {
        private final String isolatedName;
        IsolatedDatabaseContext(Context base, String isolatedName) {
            super(base);
            this.isolatedName = isolatedName;
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory) {
            return super.openOrCreateDatabase(isolatedName, mode, factory);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String name, int mode, SQLiteDatabase.CursorFactory factory, DatabaseErrorHandler errorHandler) {
            return super.openOrCreateDatabase(isolatedName, mode, factory, errorHandler);
        }
        @Override public File getDatabasePath(String name) {
            return super.getDatabasePath(isolatedName);
        }
    }
}
