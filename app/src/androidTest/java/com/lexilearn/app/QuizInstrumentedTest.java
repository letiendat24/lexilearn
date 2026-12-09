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
import com.lexilearn.app.data.repository.QuizRepository;
import com.lexilearn.app.domain.QuizGenerator;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class QuizInstrumentedTest {
    @Test public void versionOneDatabaseMigratesWithoutDroppingAttempts() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexi-quiz-migrate-"+System.nanoTime()+".db";
        Context isolated=new IsolatedContext(base,name);
        SQLiteDatabase old=isolated.openOrCreateDatabase(LexiDatabase.NAME,Context.MODE_PRIVATE,null);
        old.execSQL("CREATE TABLE users(id INTEGER PRIMARY KEY,display_name TEXT,daily_goal INTEGER,reminder_time TEXT,reminder_enabled INTEGER)");
        old.execSQL("INSERT INTO users(id,display_name,daily_goal,reminder_time,reminder_enabled) VALUES(1,'Legacy',10,'20:00',0)");
        old.execSQL("CREATE TABLE quiz_attempts(id INTEGER PRIMARY KEY,user_id INTEGER,started_at TEXT)");
        old.execSQL("INSERT INTO quiz_attempts(id,user_id,started_at) VALUES(7,1,'old')");
        old.setVersion(1);
        old.close();
        LexiDatabase helper=new LexiDatabase(isolated);
        try {
            SQLiteDatabase upgraded=helper.getWritableDatabase();
            assertEquals(1,count(upgraded,"SELECT COUNT(*) FROM quiz_attempts WHERE id=7 AND client_token IS NULL"));
            assertEquals(1,count(upgraded,"SELECT COUNT(*) FROM sqlite_master WHERE type='index' AND name='idx_quiz_attempts_token'"));
            assertEquals(1,count(upgraded,"SELECT COUNT(*) FROM users WHERE id=1 AND forgot_days=1 AND hard_days=3 AND remembered_days=7"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }

    @Test public void attemptsAreAtomicIndependentAndSnapshotsSurviveDeletion() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexi-quiz-test-"+System.nanoTime()+".db";
        LexiDatabase helper=new LexiDatabase(new IsolatedContext(base,name));
        try {
            QuizRepository repo=new QuizRepository(helper);
            List<QuizGenerator.Word> source=Arrays.asList(
                    new QuizGenerator.Word(1,"hello","xin chào"),new QuizGenerator.Word(2,"thank you","cảm ơn"),
                    new QuizGenerator.Word(3,"friend","bạn bè"),new QuizGenerator.Word(4,"family","gia đình"));
            List<QuizGenerator.Question> generated=QuizGenerator.generate(source,4,QuizGenerator.EN_VI,new Random(2));
            for (QuizGenerator.Question question:generated) question.selected=question.correct;
            long first=repo.save(1,1,"Giao tiếp hằng ngày",QuizGenerator.EN_VI,"session-a",generated,1000,2000);
            assertEquals(first,repo.save(1,1,"Giao tiếp hằng ngày",QuizGenerator.EN_VI,"session-a",generated,1000,2000));
            assertEquals(1,count(helper.getReadableDatabase(),"SELECT COUNT(*) FROM quiz_attempts"));
            assertEquals(4,count(helper.getReadableDatabase(),"SELECT COUNT(*) FROM quiz_answers"));
            assertEquals(4,repo.attempt(first,1).correct);
            long second=repo.save(1,1,"Giao tiếp hằng ngày",QuizGenerator.EN_VI,"session-b",generated,1000,4000);
            assertNotEquals(first,second);
            assertEquals(2,repo.history(1).size());
            List<QuizGenerator.Question> invalid=new ArrayList<>(generated);
            invalid.get(0).selected=-1;
            try { repo.save(1,1,"topic",QuizGenerator.EN_VI,"invalid",invalid,5000,6000); fail(); }
            catch (IllegalArgumentException expected) { }
            invalid.get(0).selected=invalid.get(0).correct;
            try { repo.save(-999,1,"topic",QuizGenerator.EN_VI,"invalid-user",invalid,5000,6000); fail(); }
            catch (SQLiteConstraintException expected) { }
            assertEquals(2,count(helper.getReadableDatabase(),"SELECT COUNT(*) FROM quiz_attempts"));
            SQLiteDatabase db=helper.getWritableDatabase();
            db.execSQL("UPDATE vocabulary SET english='edited' WHERE id=1");
            db.execSQL("DELETE FROM vocabulary WHERE topic_id=1");
            db.execSQL("DELETE FROM topics WHERE id=1");
            assertEquals(4,repo.answers(first,1).size());
            assertEquals("Giao tiếp hằng ngày",repo.attempt(first,1).topicName);
            assertEquals(4,count(db,"SELECT COUNT(*) FROM quiz_answers WHERE attempt_id="+first+" AND vocabulary_id IS NULL"));
            assertEquals(1,count(db,"SELECT COUNT(*) FROM quiz_attempts WHERE id="+first+" AND topic_id IS NULL"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }
    private static int count(SQLiteDatabase db,String sql) {
        try (Cursor cursor=db.rawQuery(sql,null)) { assertTrue(cursor.moveToFirst()); return cursor.getInt(0); }
    }
    private static final class IsolatedContext extends ContextWrapper {
        private final String name;
        IsolatedContext(Context base,String name) { super(base); this.name=name; }
        @Override public SQLiteDatabase openOrCreateDatabase(String n,int mode,SQLiteDatabase.CursorFactory f) {
            return super.openOrCreateDatabase(name,mode,f);
        }
        @Override public SQLiteDatabase openOrCreateDatabase(String n,int mode,SQLiteDatabase.CursorFactory f,DatabaseErrorHandler e) {
            return super.openOrCreateDatabase(name,mode,f,e);
        }
        @Override public File getDatabasePath(String n) { return super.getDatabasePath(name); }
    }
}
