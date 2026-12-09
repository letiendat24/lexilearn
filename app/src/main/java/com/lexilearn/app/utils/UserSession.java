package com.lexilearn.app.utils;

import android.content.Context;

/** The active local profile; vocabulary and topics are shared, progress is per profile. */
public final class UserSession {
    private static final String PREFS = "lexilearn_session";
    private static final String KEY_USER = "active_user_id";
    private UserSession() { }

    public static long id(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getLong(KEY_USER, 1L);
    }

    public static void select(Context context, long userId) {
        if (userId < 1) throw new IllegalArgumentException("invalid_user");
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_USER, userId).apply();
    }
}
