package com.lexilearn.app.model;

public final class Dashboard {
    public final String displayName;
    public final int totalWords;
    public final int studiedWords;
    public final int memorizedWords;
    public final int dueWords;
    public final int dailyGoal;
    public final int newWordsToday;
    public final int quizCount;
    public final int quizCorrect;
    public final int quizQuestions;
    public final int streak;

    public Dashboard(String displayName, int totalWords, int studiedWords, int memorizedWords, int dueWords, int dailyGoal) {
        this(displayName, totalWords, studiedWords, memorizedWords, dueWords, dailyGoal, 0, 0, 0, 0, 0);
    }

    public Dashboard(String displayName, int totalWords, int studiedWords, int memorizedWords, int dueWords,
                     int dailyGoal, int newWordsToday, int quizCount, int quizCorrect, int quizQuestions, int streak) {
        this.displayName = displayName;
        this.totalWords = totalWords;
        this.studiedWords = studiedWords;
        this.memorizedWords = memorizedWords;
        this.dueWords = dueWords;
        this.dailyGoal = dailyGoal;
        this.newWordsToday = newWordsToday;
        this.quizCount = quizCount;
        this.quizCorrect = quizCorrect;
        this.quizQuestions = quizQuestions;
        this.streak = streak;
    }
}
