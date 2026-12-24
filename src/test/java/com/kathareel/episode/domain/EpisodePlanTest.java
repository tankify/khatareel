package com.kathareel.episode.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EpisodePlanTest {

    private static final UUID STORY_ID = UUID.randomUUID();
    private static final Episode FIRST = Episode.create(1, "One", "Summary", "What now?");
    private static final Episode LAST = Episode.create(2, "Two", "Summary", "");

    @Test
    void needsACliffhangerOnEveryEpisodeButTheLast() {
        Episode flat = Episode.create(1, "One", "Summary", " ");

        assertEquals(2, new EpisodePlan(STORY_ID, List.of(FIRST, LAST)).episodes().size());
        assertThrows(IllegalArgumentException.class, () -> new EpisodePlan(STORY_ID, List.of(flat, LAST)));
    }

    @Test
    void needsEpisodesInOrder() {
        assertThrows(IllegalArgumentException.class, () -> new EpisodePlan(STORY_ID, List.of(LAST)));
        assertThrows(IllegalArgumentException.class, () -> new EpisodePlan(STORY_ID, List.of()));
    }

    @Test
    void rewritesOneEpisodeAndKeepsItsIdAndTheOthers() {
        EpisodePlan plan = new EpisodePlan(STORY_ID, List.of(FIRST, LAST));

        EpisodePlan edited = plan.rewriteEpisode(LAST.id(), "New title", "New summary", "");

        assertEquals(FIRST, edited.episodes().get(0));
        assertEquals(new Episode(LAST.id(), 2, "New title", "New summary", ""), edited.episodes().get(1));
        assertThrows(IllegalArgumentException.class,
                () -> plan.rewriteEpisode(UUID.randomUUID(), "Title", "Summary", ""));
    }
}
