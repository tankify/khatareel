package com.kathareel.episode.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.PickedStory;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EpisodeWriterTest {

    private static final PickedStory STORY = new PickedStory(UUID.randomUUID(), "The Tip", "A line", "Yuvraj sits on a green bench and sees his hero");
    private static final SeriesFormat TWO_EPISODES = new SeriesFormat(2, 60, "Hindi");
    private static final String GOOD = "{\"episodes\": [" + draft("One", "What now?") + "," + draft("Two", "") + "]}";
    private static final String TOO_FEW = "{\"episodes\": [" + draft("One", "") + "]}";

    private final List<Prompt> sent = new ArrayList<>();

    @Test
    void numbersTheEpisodesAndLinksThemToTheStory() {
        EpisodePlan plan = writerReplying(GOOD).write(STORY);

        assertEquals(STORY.id(), plan.storyId());
        assertEquals(1, plan.episodes().get(0).number());
        assertEquals("Two", plan.episodes().get(1).title());
    }

    @Test
    void sendsTheStoryAndTheFormat() {
        writerReplying(GOOD).write(STORY);

        assertTrue(sent.get(0).input().contains("sits on a green bench"));
        assertTrue(sent.get(0).instructions().contains("exactly 2 episodes"));
        assertTrue(sent.get(0).instructions().contains("Write in Hindi"));
    }

    @Test
    void ignoresACliffhangerOnTheLastEpisode() {
        String endsOpen = "{\"episodes\": [" + draft("One", "What now?") + "," + draft("Two", "More?") + "]}";

        assertEquals("", writerReplying(endsOpen).write(STORY).episodes().get(1).cliffhanger());
    }

    @Test
    void asksAgainWhenTheNumberOfEpisodesIsWrong() {
        assertEquals(2, writerReplying(TOO_FEW, GOOD).write(STORY).episodes().size());
        assertTrue(sent.get(1).instructions().contains("Expected 2 episodes but received 1"));
    }

    @Test
    void asksForNewEventsWhenAnEpisodeCopiesTheStory() {
        String copied = GOOD.replaceFirst("It happens", STORY.body());

        writerReplying(copied, GOOD).write(STORY);

        assertTrue(sent.get(1).instructions().contains("Episode 1 copies 100% of its phrases"));
    }

    @Test
    void failsClearlyWhenEveryTryIsWrong() {
        assertThrows(ModelException.class, () -> writerReplying(TOO_FEW, TOO_FEW, TOO_FEW, TOO_FEW).write(STORY));
    }

    private EpisodeWriter writerReplying(String... replies) {
        JsonModel model = new JsonModel(prompt -> {
            sent.add(prompt);
            return replies[sent.size() - 1];
        });
        return new EpisodeWriter(model, TWO_EPISODES);
    }

    private static String draft(String title, String cliffhanger) {
        return "{\"title\": \"" + title + "\", \"summary\": \"It happens\", \"cliffhanger\": \"" + cliffhanger + "\"}";
    }
}
