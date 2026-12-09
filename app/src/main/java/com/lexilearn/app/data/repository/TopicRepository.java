package com.lexilearn.app.data.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.model.Topic;
import java.util.ArrayList;
import java.util.List;

public final class TopicRepository {
    private final LexiDatabase helper;
    public TopicRepository(Context context) { helper = LexiDatabase.get(context); }
    public TopicRepository(LexiDatabase helper) { this.helper=helper; }

    public List<Topic> list(String query, long userId, String status) {
        SQLiteDatabase db = helper.getReadableDatabase();
        List<Topic> topics = new ArrayList<>();
        String filter = "%" + (query == null ? "" : query.trim()) + "%";
        String having="";
        if ("new".equals(status)) having=" HAVING COUNT(CASE WHEN p.status IN ('learning','memorized') THEN 1 END)=0";
        else if ("learning".equals(status)) having=" HAVING COUNT(CASE WHEN p.status IN ('learning','memorized') THEN 1 END)>0 AND COUNT(CASE WHEN p.status='memorized' THEN 1 END)<COUNT(v.id)";
        else if ("memorized".equals(status)) having=" HAVING COUNT(v.id)>0 AND COUNT(CASE WHEN p.status='memorized' THEN 1 END)=COUNT(v.id)";
        String sql = "SELECT t.id,t.name,t.description,t.icon,t.color,COUNT(v.id)," +
            "COUNT(CASE WHEN p.status='memorized' THEN 1 END) FROM topics t " +
            "LEFT JOIN vocabulary v ON v.topic_id=t.id " +
            "LEFT JOIN learning_progress p ON p.vocabulary_id=v.id AND p.user_id=? " +
            "WHERE t.name LIKE ? OR t.description LIKE ? GROUP BY t.id" + having + " ORDER BY t.name COLLATE NOCASE";
        try (Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(userId), filter, filter})) {
            while (cursor.moveToNext()) topics.add(read(cursor));
        }
        return topics;
    }

    public List<Topic> list(String query, long userId) { return list(query,userId,"all"); }
    public List<Topic> list() { return list("", 1L,"all"); }

    public Topic get(long id, long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT t.id,t.name,t.description,t.icon,t.color,COUNT(v.id)," +
            "COUNT(CASE WHEN p.status='memorized' THEN 1 END) FROM topics t " +
            "LEFT JOIN vocabulary v ON v.topic_id=t.id LEFT JOIN learning_progress p " +
            "ON p.vocabulary_id=v.id AND p.user_id=? WHERE t.id=? GROUP BY t.id";
        try (Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(userId), String.valueOf(id)})) {
            return cursor.moveToFirst() ? read(cursor) : null;
        }
    }

    private static Topic read(Cursor c) {
        return new Topic(c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getInt(5), c.getInt(6));
    }

    public long save(long id, String name, String description) {
        return save(id,name,description,null,null);
    }

    public long save(long id, String name, String description, String icon, String color) {
        if (icon != null && !(icon.equals("book") || icon.equals("chat") || icon.equals("travel") ||
            icon.equals("computer") || icon.equals("food") || icon.equals("star")))
            throw new IllegalArgumentException("invalid_topic_icon");
        if (color != null && !(color.equals("#3F51B5") || color.equals("#00BCD4") ||
            color.equals("#009688") || color.equals("#795548") || color.equals("#F44336") ||
            color.equals("#9C27B0")))
            throw new IllegalArgumentException("invalid_topic_color");
        String cleaned = name == null ? "" : name.trim();
        if (cleaned.isEmpty() || cleaned.length() > 100) throw new IllegalArgumentException("invalid_topic_name");
        ContentValues values = new ContentValues();
        values.put("name", cleaned);
        values.put("description", description == null ? "" : description.trim());
        if (icon != null) values.put("icon",icon);
        if (color != null) values.put("color",color);
        SQLiteDatabase db = helper.getWritableDatabase();
        try {
            if (id <= 0) return db.insertOrThrow("topics", null, values);
            if (db.update("topics", values, "id=?", new String[]{String.valueOf(id)}) != 1)
                throw new IllegalArgumentException("missing_topic");
            return id;
        } catch (SQLiteConstraintException exception) { throw new IllegalArgumentException("duplicate_topic", exception); }
    }

    public void delete(long id) {
        SQLiteDatabase db = helper.getWritableDatabase();
        try {
            if (db.delete("topics", "id=?", new String[]{String.valueOf(id)}) != 1)
                throw new IllegalArgumentException("missing_topic");
        } catch (SQLiteConstraintException exception) { throw new IllegalStateException("topic_has_words", exception); }
    }
}
