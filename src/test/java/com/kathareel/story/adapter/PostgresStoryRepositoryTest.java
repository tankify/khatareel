package com.kathareel.story.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.kathareel.database.Database;
import com.kathareel.database.DatabaseException;
import com.kathareel.database.SchemaMigrator;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/**
 * Runs against a real PostgreSQL when KATHAREEL_TEST_DB_URL is set, and is skipped otherwise.
 * It works in its own temporary schema and removes it afterwards, so your saved stories are never touched.
 */
class PostgresStoryRepositoryTest {

    private static final String URL = System.getenv("KATHAREEL_TEST_DB_URL");
    private static final String USER = System.getProperty("user.name");

    @Test
    void readsBackExactlyWhatWasSaved() {
        withRepository(repository -> {
            StoryBatch batch = batch("It's a \"quoted\" idea; DROP TABLE ideas; -- नमस्ते");
            repository.save(batch);

            assertEquals(batch, repository.find(batch.id()).orElseThrow());
            assertTrue(repository.find(UUID.randomUUID()).isEmpty());
        });
    }

    @Test
    void updatesThePickWithoutCopyingStories() {
        withRepository(repository -> {
            StoryBatch batch = batch("An idea");
            repository.save(batch);
            StoryBatch picked = batch.select(batch.stories().get(1).story().id());
            repository.save(picked);

            assertEquals(List.of(picked), repository.findRecent(10));
        });
    }

    @Test
    void listsTheNewestFirstUpToTheLimit() {
        withRepository(repository -> {
            repository.save(batch("First"));
            repository.save(batch("Second"));
            repository.save(batch("Third"));

            List<String> ideas = repository.findRecent(2).stream().map(batch -> batch.idea().text()).toList();
            assertEquals(List.of("Third", "Second"), ideas);
        });
    }

    @Test
    void savesNothingWhenOnePartFails() {
        withRepository(repository -> {
            StoryBatch batch = batch("An idea");
            StoryBatch broken = new StoryBatch(batch.id(), batch.idea(), batch.stories(), UUID.randomUUID());

            assertThrows(DatabaseException.class, () -> repository.save(broken));
            assertTrue(repository.findRecent(10).isEmpty());
        });
    }

    private static void withRepository(Consumer<StoryRepository> check) {
        assumeTrue(URL != null, "KATHAREEL_TEST_DB_URL is not set");
        String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
        Database admin = new Database(URL, USER, "");
        execute(admin, "CREATE SCHEMA " + schema);
        try {
            Database database = new Database(URL + "?currentSchema=" + schema, USER, "");
            new SchemaMigrator(database).migrate();
            new SchemaMigrator(database).migrate();
            check.accept(new PostgresStoryRepository(database));
        } finally {
            execute(admin, "DROP SCHEMA " + schema + " CASCADE");
        }
    }

    private static void execute(Database database, String sql) {
        database.inTransaction(connection -> {
            try (var statement = connection.createStatement()) {
                return statement.execute(sql);
            }
        });
    }

    private static StoryBatch batch(String idea) {
        Idea saved = Idea.of(idea);
        return StoryBatch.rank(saved, List.of(story(saved, "One", 9), story(saved, "Two", 5)));
    }

    private static ScoredStory story(Idea idea, String title, int mark) {
        return new ScoredStory(Story.writtenFor(idea, title, "logline", "body"),
                new Score(mark, mark, mark, true, "reason"));
    }
}
