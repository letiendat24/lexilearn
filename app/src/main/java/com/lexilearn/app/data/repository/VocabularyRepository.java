package com.lexilearn.app.data.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.model.Vocabulary;
import java.util.ArrayList;
import java.util.List;

public final class VocabularyRepository {
    private final LexiDatabase helper;
    public VocabularyRepository(Context context) { helper=LexiDatabase.get(context); }
    public VocabularyRepository(LexiDatabase helper) { this.helper=helper; }

    public List<Vocabulary> list(long topicId, long userId, String query, String status) {
        String filter = "%" + (query == null ? "" : query.trim()) + "%";
        String selected = status == null ? "all" : status;
        List<Vocabulary> result = new ArrayList<>();
        String sql = "SELECT v.id,v.topic_id,v.english,v.vietnamese,v.phonetic,v.example,v.translation," +
            "COALESCE(p.status,'new') FROM vocabulary v LEFT JOIN learning_progress p " +
            "ON p.vocabulary_id=v.id AND p.user_id=? WHERE v.topic_id=? " +
            "AND (v.english LIKE ? OR v.vietnamese LIKE ?) " +
            "AND (?='all' OR COALESCE(p.status,'new')=?) ORDER BY v.english COLLATE NOCASE";
        try (Cursor c=helper.getReadableDatabase().rawQuery(sql,new String[]{String.valueOf(userId),String.valueOf(topicId),filter,filter,selected,selected})) {
            while (c.moveToNext()) result.add(read(c));
        }
        return result;
    }

    public Vocabulary get(long id, long userId) {
        String sql = "SELECT v.id,v.topic_id,v.english,v.vietnamese,v.phonetic,v.example,v.translation," +
            "COALESCE(p.status,'new') FROM vocabulary v LEFT JOIN learning_progress p " +
            "ON p.vocabulary_id=v.id AND p.user_id=? WHERE v.id=?";
        try (Cursor c=helper.getReadableDatabase().rawQuery(sql,new String[]{String.valueOf(userId),String.valueOf(id)})) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    private static Vocabulary read(Cursor c) {
        return new Vocabulary(c.getLong(0),c.getLong(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.getString(7));
    }

    public long save(long id, long topicId, String english, String vietnamese, String phonetic, String example, String translation) {
        String word = english == null ? "" : english.trim();
        String meaning = vietnamese == null ? "" : vietnamese.trim();
        if (word.isEmpty()) throw new IllegalArgumentException("missing_english");
        if (meaning.isEmpty()) throw new IllegalArgumentException("missing_vietnamese");
        ContentValues values = new ContentValues();
        values.put("topic_id",topicId); values.put("english",word); values.put("vietnamese",meaning);
        values.put("phonetic",phonetic == null ? "" : phonetic.trim());
        values.put("example",example == null ? "" : example.trim());
        values.put("translation",translation == null ? "" : translation.trim());
        SQLiteDatabase db=helper.getWritableDatabase();
        try {
            if (id <= 0) return db.insertOrThrow("vocabulary",null,values);
            if (db.update("vocabulary",values,"id=? AND topic_id=?",new String[]{String.valueOf(id),String.valueOf(topicId)}) != 1)
                throw new IllegalArgumentException("missing_vocabulary");
            return id;
        } catch (SQLiteConstraintException exception) {
            try (Cursor c=db.rawQuery("SELECT 1 FROM topics WHERE id=?",new String[]{String.valueOf(topicId)})) {
                if (!c.moveToFirst()) throw new IllegalArgumentException("missing_topic",exception);
            }
            throw new IllegalArgumentException("duplicate_word",exception);
        }
    }

    public void delete(long id) {
        if (helper.getWritableDatabase().delete("vocabulary","id=?",new String[]{String.valueOf(id)}) != 1)
            throw new IllegalArgumentException("missing_vocabulary");
    }
}
