package com.lexilearn.app.model;

import java.util.List;

/** Extended read model powering the Stitch Home and Statistics screens from real SQLite data. */
public final class DashboardOverview {
    public final Dashboard dashboard;
    public final boolean reminderEnabled;
    public final String reminderTime;
    public final int learningWords;
    public final int newWords;
    public final boolean[] weekStudied;
    /** Distinct words rated each day, including reviews; Monday to Sunday. */
    public final int[] weekCounts;
    /** Words first rated on each day, for comparison with the daily goal. */
    public final int[] weekNewCounts;
    public final long recentTopicId;
    public final String recentTopicName;
    public final String recentWordEnglish;
    public final String recentWordPhonetic;
    public final String recentWordVietnamese;
    public final List<Topic> topics;

    public DashboardOverview(
            Dashboard dashboard,
            boolean reminderEnabled,
            String reminderTime,
            int learningWords,
            int newWords,
            boolean[] weekStudied,
            int[] weekCounts,
            int[] weekNewCounts,
            long recentTopicId,
            String recentTopicName,
            String recentWordEnglish,
            String recentWordPhonetic,
            String recentWordVietnamese,
            List<Topic> topics) {
        this.dashboard = dashboard;
        this.reminderEnabled = reminderEnabled;
        this.reminderTime = reminderTime;
        this.learningWords = learningWords;
        this.newWords = newWords;
        this.weekStudied = weekStudied;
        this.weekCounts = weekCounts;
        this.weekNewCounts = weekNewCounts;
        this.recentTopicId = recentTopicId;
        this.recentTopicName = recentTopicName;
        this.recentWordEnglish = recentWordEnglish;
        this.recentWordPhonetic = recentWordPhonetic;
        this.recentWordVietnamese = recentWordVietnamese;
        this.topics = topics;
    }
}
