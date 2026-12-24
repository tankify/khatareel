package com.kathareel.story.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Story;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoryWriterTest {

    private static final Idea IDEA = Idea.of("A boy asks for cricket tips");

    private final List<Prompt> sent = new ArrayList<>();

    @Test
    void givesEveryStoryItsOwnIdAndLinksItToTheIdea() {
        List<Story> stories = writerReplying(draft("One", "first") + "," + draft("Two", "second")).write(IDEA, 2);

        assertEquals("One", stories.get(0).title());
        assertEquals(IDEA.id(), stories.get(0).ideaId());
        assertEquals(IDEA.id(), stories.get(1).ideaId());
        assertFalse(stories.get(0).id().equals(stories.get(1).id()));
    }

    @Test
    void sendsTheIdeaAndTheStoryCountToTheModel() {
        writerReplying(draft("One", "first")).write(IDEA, 1);

        assertTrue(sent.get(0).input().contains(IDEA.text()));
        assertTrue(sent.get(0).instructions().contains("Write 1 stories"));
    }

    @Test
    void rejectsTheWrongNumberOfStories() {
        assertThrows(IllegalStateException.class, () -> writerReplying(draft("One", "first")).write(IDEA, 3));
    }

    @Test
    void rejectsTheSameStoryTwice() {
        String twice = draft("One", "same") + "," + draft("Two", "same");

        assertThrows(IllegalStateException.class, () -> writerReplying(twice).write(IDEA, 2));
    }

    @Test
    void rejectsAStoryWithoutABody() {
        assertThrows(IllegalArgumentException.class, () -> writerReplying(draft("One", " ")).write(IDEA, 1));
    }

    private StoryWriter writerReplying(String drafts) {
        return new StoryWriter(new JsonModel(prompt -> {
            sent.add(prompt);
            return "{\"stories\": [" + drafts + "]}";
        }));
    }

    private static String draft(String title, String body) {
        return "{\"title\": \"" + title + "\", \"logline\": \"A line\", \"body\": \"" + body + "\"}";
    }
}
