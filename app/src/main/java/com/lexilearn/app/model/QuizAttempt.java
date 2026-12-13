package com.lexilearn.app.model;

import com.lexilearn.app.domain.QuizDuration;

public final class QuizAttempt {
    public final long id;
    public final String topicName, format, startedAt, completedAt;
    public final long durationMillis;
    public final int total, correct;
    public QuizAttempt(long id, String topicName, String format, int total, int correct, String startedAt, String completedAt) {
        this.id = id; this.topicName = topicName; this.format = format;
        this.total = total; this.correct = correct; this.startedAt = startedAt; this.completedAt = completedAt;
        this.durationMillis = QuizDuration.between(startedAt, completedAt);
    }
}
