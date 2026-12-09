package com.lexilearn.app.model;

public final class Topic {
    public final long id;
    public final String name;
    public final String description;
    public final String icon;
    public final String color;
    public final int wordCount;
    public final int memorizedCount;

    public Topic(long id, String name, String description, String icon, String color, int wordCount, int memorizedCount) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.color = color;
        this.wordCount = wordCount;
        this.memorizedCount = memorizedCount;
    }
}
