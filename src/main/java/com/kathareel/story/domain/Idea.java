package com.kathareel.story.domain;

import java.util.UUID;

/** The one-line idea a creator types in. */
public record Idea(UUID id, String text) {

    private static final int MAX_LENGTH = 500;

    public Idea {
        text = text == null ? "" : text.strip();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("The idea is empty. Type one or two sentences.");
        }
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("The idea is too long. Keep it under " + MAX_LENGTH + " characters.");
        }
    }

    public static Idea of(String text) {
        return new Idea(UUID.randomUUID(), text);
    }
}
