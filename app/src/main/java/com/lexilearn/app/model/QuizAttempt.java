package com.lexilearn.app.model;

public final class QuizAttempt {
    public final long id;
    public final String topicName, format, completedAt;
    public final int total, correct;
    public QuizAttempt(long id, String topicName, String format, int total, int correct, String completedAt) {
        this.id = id; this.topicName = topicName; this.format = format;
        this.total = total; this.correct = correct; this.completedAt = completedAt;
    }
}
