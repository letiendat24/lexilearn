package com.lexilearn.app.model;

public final class Vocabulary {
    public final long id, topicId;
    public final String english, vietnamese, phonetic, example, translation, status;
    public Vocabulary(long id, long topicId, String english, String vietnamese, String phonetic,
                      String example, String translation, String status) {
        this.id=id; this.topicId=topicId; this.english=english; this.vietnamese=vietnamese;
        this.phonetic=phonetic; this.example=example; this.translation=translation; this.status=status;
    }
}
