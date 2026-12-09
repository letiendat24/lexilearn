package com.lexilearn.app.data.repository;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.lexilearn.app.data.db.LexiDatabase;
import com.lexilearn.app.model.UserProfile;
import java.util.ArrayList;
import java.util.List;

public final class ProfileRepository {
    private final LexiDatabase helper;
    public ProfileRepository(Context context) { helper = LexiDatabase.get(context); }
    public ProfileRepository(LexiDatabase helper) { this.helper = helper; }

    public List<UserProfile> list() {
        List<UserProfile> result = new ArrayList<>();
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT id,display_name,daily_goal,reminder_time,reminder_enabled,forgot_days,hard_days,remembered_days FROM users ORDER BY id", null)) {
            while (c.moveToNext()) result.add(read(c));
        }
        return result;
    }

    public UserProfile get(long id) {
        try (Cursor c = helper.getReadableDatabase().rawQuery(
                "SELECT id,display_name,daily_goal,reminder_time,reminder_enabled,forgot_days,hard_days,remembered_days FROM users WHERE id=?",
                new String[]{String.valueOf(id)})) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    public long save(long id, String name, int goal, String time, boolean enabled,
                     int forgotDays, int hardDays, int rememberedDays) {
        return save(id, name, goal, time, enabled, forgotDays, hardDays, rememberedDays, null);
    }

    /** A create token identifies one button press across Activity recreation. */
    public long save(long id, String name, int goal, String time, boolean enabled,
                     int forgotDays, int hardDays, int rememberedDays, String createToken) {
        String cleaned = name == null ? "" : name.trim();
        if (cleaned.isEmpty() || cleaned.length() > 100 || goal < 1 || goal > 100 ||
                time == null || !time.matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]") ||
                forgotDays < 1 || forgotDays > 30 || hardDays < 1 || hardDays > 30 ||
                rememberedDays < 1 || rememberedDays > 30)
            throw new IllegalArgumentException("invalid_profile");
        ContentValues values = new ContentValues();
        values.put("display_name", cleaned);
        values.put("daily_goal", goal);
        values.put("reminder_time", time);
        values.put("reminder_enabled", enabled ? 1 : 0);
        values.put("forgot_days", forgotDays);
        values.put("hard_days", hardDays);
        values.put("remembered_days", rememberedDays);
        SQLiteDatabase db = helper.getWritableDatabase();
        if (id < 1) {
            if (createToken == null) return db.insertOrThrow("users", null, values);
            if (createToken.isEmpty()) throw new IllegalArgumentException("invalid_create_token");
            db.beginTransaction();
            try {
                try (Cursor existing = db.rawQuery("SELECT id FROM users WHERE create_token=?",
                        new String[]{createToken})) {
                    if (existing.moveToFirst()) {
                        long existingId = existing.getLong(0);
                        db.setTransactionSuccessful();
                        return existingId;
                    }
                }
                values.put("create_token", createToken);
                long createdId = db.insertOrThrow("users", null, values);
                db.setTransactionSuccessful();
                return createdId;
            } finally { db.endTransaction(); }
        }
        if (db.update("users", values, "id=?", new String[]{String.valueOf(id)}) != 1)
            throw new IllegalArgumentException("missing_profile");
        return id;
    }

    private static UserProfile read(Cursor c) {
        return new UserProfile(c.getLong(0), c.getString(1), c.getInt(2), c.getString(3), c.getInt(4) == 1,
                c.getInt(5), c.getInt(6), c.getInt(7));
    }
}
