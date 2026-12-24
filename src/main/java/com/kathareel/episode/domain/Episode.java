package com.kathareel.episode.domain;

import java.util.UUID;

/**
 * One episode of the outline.
 *
 * @param number      its place in the series, starting at 1
 * @param cliffhanger the open question it ends on; empty for the last episode
 */
public record Episode(UUID id, int number, String title, String summary, String cliffhanger) {

    public Episode {
        title = requireText(title, "title", number);
        summary = requireText(summary, "summary", number);
        cliffhanger = cliffhanger == null ? "" : cliffhanger.strip();
    }

    public static Episode create(int number, String title, String summary, String cliffhanger) {
        return new Episode(UUID.randomUUID(), number, title, summary, cliffhanger);
    }

    Episode rewrite(String newTitle, String newSummary, String newCliffhanger) {
        return new Episode(id, number, newTitle, newSummary, newCliffhanger);
    }

    private static String requireText(String value, String field, int number) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Episode " + number + " needs a " + field + ".");
        }
        return value.strip();
    }
}
