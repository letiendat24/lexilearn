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
import com.lexilearn.app.data.repository.DashboardRepository;
import com.lexilearn.app.domain.QuizGenerator;
import com.lexilearn.app.model.Dashboard;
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
            assertEquals(1000,repo.attempt(first,1).durationMillis);
            assertNull(repo.attempt(first,999));
            assertTrue(repo.answers(first,999).isEmpty());
            assertTrue(repo.history(999).isEmpty());
            long second=repo.save(1,1,"Giao tiếp hằng ngày",QuizGenerator.EN_VI,"session-b",generated,1000,4000);
            assertNotEquals(first,second);
            assertEquals(2,repo.history(1).size());
            assertEquals(3000,repo.history(1).get(0).durationMillis);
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
            List<QuizGenerator.Question> snapshots=repo.answers(first,1);
            for (int i=0;i<generated.size();i++) {
                assertEquals(generated.get(i).text,snapshots.get(i).text);
                assertArrayEquals(generated.get(i).options,snapshots.get(i).options);
                assertEquals(generated.get(i).correct,snapshots.get(i).correct);
                assertEquals(generated.get(i).selected,snapshots.get(i).selected);
            }
            assertEquals("Giao tiếp hằng ngày",repo.attempt(first,1).topicName);
            assertEquals(1000,repo.attempt(first,1).durationMillis);
            assertEquals(4,count(db,"SELECT COUNT(*) FROM quiz_answers WHERE attempt_id="+first+" AND vocabulary_id IS NULL"));
            assertEquals(1,count(db,"SELECT COUNT(*) FROM quiz_attempts WHERE id="+first+" AND topic_id IS NULL"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }

    @Test public void failedAnswerInsertRollsBackAttemptAndEarlierAnswers() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexi-quiz-rollback-"+System.nanoTime()+".db";
        LexiDatabase helper=new LexiDatabase(new IsolatedContext(base,name));
        try {
            SQLiteDatabase db=helper.getWritableDatabase();
            db.execSQL("CREATE TRIGGER fail_second_answer BEFORE INSERT ON quiz_answers WHEN NEW.question_order=1 BEGIN SELECT RAISE(ABORT,'test failure'); END");
            List<QuizGenerator.Word> words=Arrays.asList(new QuizGenerator.Word(1,"a","một"),
                    new QuizGenerator.Word(2,"b","hai"),new QuizGenerator.Word(3,"c","ba"),new QuizGenerator.Word(4,"d","bốn"));
            List<QuizGenerator.Question> questions=QuizGenerator.generate(words,4,QuizGenerator.MIXED,new Random(5));
            for (QuizGenerator.Question question:questions) question.selected=question.correct;
            try { new QuizRepository(helper).save(1,1,"topic",QuizGenerator.MIXED,"rollback",questions,1000,2000); fail(); }
            catch (SQLiteConstraintException expected) { }
            assertEquals(0,count(db,"SELECT COUNT(*) FROM quiz_attempts"));
            assertEquals(0,count(db,"SELECT COUNT(*) FROM quiz_answers"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }

    @Test public void deletingHistoryCascadesAnswersAndOnlyAffectsItsProfile() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexi-quiz-delete-"+System.nanoTime()+".db";
        LexiDatabase helper=new LexiDatabase(new IsolatedContext(base,name));
        try {
            SQLiteDatabase db=helper.getWritableDatabase();
            db.execSQL("INSERT INTO users(id,display_name) VALUES(2,'Other profile')");
            QuizRepository repo=new QuizRepository(helper);
            List<QuizGenerator.Question> questions=answeredQuestions(db);
            long first=repo.save(1,1,"Chủ đề A",QuizGenerator.MIXED,"first",questions,1000,2000);
            repo.save(1,1,"Chủ đề A",QuizGenerator.MIXED,"second",questions,1000,3000);
            repo.save(1,2,"Chủ đề B",QuizGenerator.MIXED,"third",questions,1000,4000);
            long other=repo.save(2,1,"Chủ đề A",QuizGenerator.MIXED,"first",questions,1000,2000);
            assertFalse(repo.delete(other,1));
            assertFalse(repo.delete(first,2));
            assertEquals(16,count(db,"SELECT COUNT(*) FROM quiz_answers"));
            assertTrue(repo.delete(first,1));
            assertFalse(repo.delete(first,1));
            assertNull(repo.attempt(first,1));
            assertEquals(0,count(db,"SELECT COUNT(*) FROM quiz_answers WHERE attempt_id="+first));
            assertEquals(12,count(db,"SELECT COUNT(*) FROM quiz_answers"));
            Dashboard dashboard=new DashboardRepository(helper).get(1);
            assertEquals(2,dashboard.quizCount);
            assertEquals(8,dashboard.quizCorrect);
            assertEquals(8,dashboard.quizQuestions);
            assertEquals(2,repo.deleteAll(1));
            assertEquals(0,repo.deleteAll(1));
            assertTrue(repo.history(1).isEmpty());
            assertEquals(4,count(db,"SELECT COUNT(*) FROM quiz_answers"));
            assertEquals(1,repo.history(2).size());
            assertEquals(4,repo.answers(other,2).size());
            assertEquals(0,new DashboardRepository(helper).get(1).quizCount);
            assertEquals(24,count(db,"SELECT COUNT(*) FROM vocabulary"));
            assertEquals(4,count(db,"SELECT COUNT(*) FROM topics"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }

    @Test public void failedDeleteAllLeavesAttemptsAndAnswersIntact() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexi-quiz-delete-rollback-"+System.nanoTime()+".db";
        LexiDatabase helper=new LexiDatabase(new IsolatedContext(base,name));
        try {
            SQLiteDatabase db=helper.getWritableDatabase();
            QuizRepository repo=new QuizRepository(helper);
            List<QuizGenerator.Question> questions=answeredQuestions(db);
            long first=repo.save(1,1,"topic",QuizGenerator.MIXED,"first",questions,1000,2000);
            long second=repo.save(1,1,"topic",QuizGenerator.MIXED,"second",questions,1000,3000);
            db.execSQL("CREATE TRIGGER fail_second_delete BEFORE DELETE ON quiz_attempts WHEN OLD.id="+second
                    +" BEGIN SELECT RAISE(ABORT,'test delete failure'); END");
            try { repo.deleteAll(1); fail(); }
            catch (SQLiteConstraintException expected) { }
            assertEquals(2,repo.history(1).size());
            assertEquals(4,repo.answers(first,1).size());
            assertEquals(4,repo.answers(second,1).size());
            assertEquals(8,count(db,"SELECT COUNT(*) FROM quiz_answers"));
            db.execSQL("DROP TRIGGER fail_second_delete");
            assertEquals(2,repo.deleteAll(1));
            assertEquals(0,count(db,"SELECT COUNT(*) FROM quiz_answers"));
        } finally { helper.close(); base.deleteDatabase(name); }
    }

    private static List<QuizGenerator.Question> answeredQuestions(SQLiteDatabase db) {
        List<QuizGenerator.Word> words=new ArrayList<>();
        try (Cursor cursor=db.rawQuery("SELECT id,english,vietnamese FROM vocabulary WHERE topic_id=1",null)) {
            while (cursor.moveToNext()) words.add(new QuizGenerator.Word(cursor.getLong(0),cursor.getString(1),cursor.getString(2)));
        }
        List<QuizGenerator.Question> questions=QuizGenerator.generate(words,4,QuizGenerator.MIXED,new Random(3));
        for (QuizGenerator.Question question:questions) question.selected=question.correct;
        return questions;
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
