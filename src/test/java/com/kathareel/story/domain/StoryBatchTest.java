package com.kathareel.story.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoryBatchTest {

    private static final Idea IDEA = Idea.of("A boy asks for cricket tips");

    @Test
    void putsTheBestStoryFirst() {
        StoryBatch batch = StoryBatch.rank(IDEA, List.of(story("Weak", 3, true), story("Strong", 9, true)));

        assertEquals("Strong", batch.stories().get(0).story().title());
    }

    @Test
    void dropsUnsafeStoriesEvenWithTopMarks() {
        StoryBatch batch = StoryBatch.rank(IDEA, List.of(story("Unsafe", 10, false), story("Safe", 5, true)));

        assertEquals(1, batch.stories().size());
        assertEquals("Safe", batch.stories().get(0).story().title());
    }

    @Test
    void failsWhenEveryStoryIsUnsafe() {
        assertThrows(IllegalStateException.class, () -> StoryBatch.rank(IDEA, List.of(story("Unsafe", 10, false))));
    }

    @Test
    void remembersThePickedStoryAndRejectsUnknownOnes() {
        StoryBatch batch = StoryBatch.rank(IDEA, List.of(story("Only", 5, true)));
        UUID storyId = batch.stories().get(0).story().id();

        assertEquals(storyId, batch.select(storyId).selectedStoryId());
        assertThrows(IllegalArgumentException.class, () -> batch.select(UUID.randomUUID()));
    }

    @Test
    void rejectsEmptyAndVeryLongIdeas() {
        assertThrows(IllegalArgumentException.class, () -> Idea.of("   "));
        assertThrows(IllegalArgumentException.class, () -> Idea.of("x".repeat(501)));
    }

    private static ScoredStory story(String title, int mark, boolean safe) {
        return new ScoredStory(Story.writtenFor(IDEA, title, "logline", "body"), new Score(mark, mark, mark, safe, "reason"));
    }
}
