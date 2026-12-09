package com.lexilearn.app.model;

public final class UserProfile {
    public final long id;
    public final String displayName;
    public final int dailyGoal;
    public final String reminderTime;
    public final boolean reminderEnabled;
    public final int forgotDays, hardDays, rememberedDays;

    public UserProfile(long id, String displayName, int dailyGoal, String reminderTime, boolean reminderEnabled,
                       int forgotDays, int hardDays, int rememberedDays) {
        this.id = id;
        this.displayName = displayName;
        this.dailyGoal = dailyGoal;
        this.reminderTime = reminderTime;
        this.reminderEnabled = reminderEnabled;
        this.forgotDays = forgotDays;
        this.hardDays = hardDays;
        this.rememberedDays = rememberedDays;
    }
}
