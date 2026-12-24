package com.kathareel.story.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.TextModel;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.StoryBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Runs the whole step, from idea to saved stories, on the sample model. */
class CreateStoriesTest {

    private static final Idea IDEA = Idea.of("Yuvraj meets a famous batter in Shivaji Park");

    private final List<StoryBatch> saved = new ArrayList<>();

    @Test
    void writesScoresRanksAndSavesStories() {
        TextModel sample = TextModelFactory.create(new Settings(Map.of("KATHAREEL_PROVIDER", "sample")));

        StoryBatch batch = createStories(sample).from(IDEA);

        assertEquals(3, batch.stories().size());
        assertEquals("Sample: Watch the Ball", batch.stories().get(0).story().title());
        assertEquals(List.of(batch), saved);
    }

    @Test
    void savesNothingWhenTheJudgeMissesAStory() {
        TextModel badJudge = prompt -> prompt.name().startsWith("story-judge")
                ? "{\"scores\": []}"
                : "{\"stories\": [" + draft("one") + "," + draft("two") + "," + draft("three") + "]}";

        assertThrows(IllegalStateException.class, () -> createStories(badJudge).from(IDEA));
        assertTrue(saved.isEmpty());
    }

    private static String draft(String body) {
        return "{\"title\": \"T\", \"logline\": \"L\", \"body\": \"" + body + "\"}";
    }

    private CreateStories createStories(TextModel model) {
        JsonModel json = new JsonModel(model);
        return new CreateStories(new StoryWriter(json), new StoryJudge(json), new StoryRepository() {
            @Override
            public void save(StoryBatch batch) {
                saved.add(batch);
            }

            @Override
            public Optional<StoryBatch> find(UUID batchId) {
                return Optional.empty();
            }
        });
    }
}
