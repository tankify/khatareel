package com.kathareel.story.domain;

import java.util.UUID;

/** One candidate story written from an idea. It keeps the idea's ID, not the whole idea. */
public record Story(UUID id, UUID ideaId, String title, String logline, String body) {

    public Story {
        requireText(title, "title");
        requireText(logline, "logline");
        requireText(body, "body");
    }

    public static Story writtenFor(Idea idea, String title, String logline, String body) {
        return new Story(UUID.randomUUID(), idea.id(), title, logline, body);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("A story needs a " + field + ".");
        }
    }
}
