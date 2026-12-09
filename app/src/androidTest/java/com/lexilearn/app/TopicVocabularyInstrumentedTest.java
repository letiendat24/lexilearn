package com.lexilearn.app;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.data.repository.TopicRepository;
import com.lexilearn.app.data.repository.VocabularyRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class TopicVocabularyInstrumentedTest {
    @Test public void crudSearchUniquenessAndPersistence() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name="lexilearn-crud-test-"+System.nanoTime()+".db";
        LexiDatabase db=new LexiDatabase(new ContextWrapper(base) {
            @Override public SQLiteDatabase openOrCreateDatabase(String ignored,int mode,SQLiteDatabase.CursorFactory factory) {
                return super.openOrCreateDatabase(name,mode,factory);
            }
            @Override public SQLiteDatabase openOrCreateDatabase(String ignored,int mode,SQLiteDatabase.CursorFactory factory,DatabaseErrorHandler handler) {
                return super.openOrCreateDatabase(name,mode,factory,handler);
            }
            @Override public File getDatabasePath(String ignored) { return super.getDatabasePath(name); }
        });
        try {
            TopicRepository topics=new TopicRepository(db);
            VocabularyRepository words=new VocabularyRepository(db);
            long first=topics.save(0,"My Topic","Description","star","#9C27B0");
            long second=topics.save(0,"Another Topic","");
            assertNotNull(topics.get(first,1));
            assertEquals("star",topics.get(first,1).icon);
            assertEquals("#9C27B0",topics.get(first,1).color);
            assertEquals(1,topics.list("My Topic",1).size());
            topics.save(first,"Renamed Topic","Updated");
            assertEquals("Updated",topics.get(first,1).description);
            long word=words.save(0,first,"Example","ví dụ","/ɪɡˈzɑːmpəl/","An example.","Một ví dụ.");
            assertEquals(1,words.list(first,1,"Exam","new").size());
            assertEquals(1,topics.list("Renamed",1,"new").size());
            db.getWritableDatabase().execSQL("INSERT INTO learning_progress(user_id,vocabulary_id,status) VALUES(1,"+word+",'learning')");
            assertEquals(1,topics.list("Renamed",1,"learning").size());
            assertEquals(0,topics.list("Renamed",1,"new").size());
            assertEquals(1,words.list(first,1,"Exam","learning").size());
            db.getWritableDatabase().execSQL("UPDATE learning_progress SET status='memorized' WHERE user_id=1 AND vocabulary_id="+word);
            assertEquals(1,topics.list("Renamed",1,"memorized").size());
            assertEquals(1,words.list(first,1,"Exam","memorized").size());
            try { words.save(0,999999,"orphan","không có chủ đề","","",""); fail("missing topic FK"); }
            catch (IllegalArgumentException expected) { assertEquals("missing_topic",expected.getMessage()); }
            try { words.save(0,first,"example","khác","","",""); fail("same topic duplicate"); }
            catch (IllegalArgumentException expected) { assertEquals("duplicate_word",expected.getMessage()); }
            long other=words.save(0,second,"Example","ví dụ","","","");
            assertTrue(other>0);
            try { topics.delete(first); fail("topic with words must be restricted"); }
            catch (IllegalStateException expected) { assertEquals("topic_has_words",expected.getMessage()); }
            db.close();
            db.getWritableDatabase();
            assertEquals("Example",words.get(word,1).english);
            words.save(word,first,"Example","minh họa","","","");
            assertEquals("minh họa",words.get(word,1).vietnamese);
            words.delete(word);
            assertNull(words.get(word,1));
            topics.delete(first);
            assertNull(topics.get(first,1));
        } finally { db.close(); base.deleteDatabase(name); }
    }
}
