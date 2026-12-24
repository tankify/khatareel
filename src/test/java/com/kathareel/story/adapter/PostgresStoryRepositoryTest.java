package com.kathareel.story.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.account.Accounts;
import com.kathareel.database.DatabaseException;
import com.kathareel.database.SchemaMigrator;
import com.kathareel.database.TestDatabase;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.time.InstantSource;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class PostgresStoryRepositoryTest {

    private UUID owner;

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

            assertEquals(List.of(picked), repository.findRecent(owner, 10));
        });
    }

    @Test
    void listsTheNewestFirstUpToTheLimit() {
        withRepository(repository -> {
            repository.save(batch("First"));
            repository.save(batch("Second"));
            repository.save(batch("Third"));

            List<String> ideas = repository.findRecent(owner, 2).stream().map(batch -> batch.idea().text()).toList();
            assertEquals(List.of("Third", "Second"), ideas);
        });
    }

    @Test
    void listsOnlyThePersonsOwnIdeas() {
        withRepository(repository -> {
            repository.save(batch("Mine"));

            assertTrue(repository.findRecent(UUID.randomUUID(), 10).isEmpty());
        });
    }

    @Test
    void savesNothingWhenOnePartFails() {
        withRepository(repository -> {
            StoryBatch batch = batch("An idea");
            StoryBatch broken = new StoryBatch(batch.id(), batch.idea(), batch.stories(), UUID.randomUUID());

            assertThrows(DatabaseException.class, () -> repository.save(broken));
            assertTrue(repository.findRecent(owner, 10).isEmpty());
        });
    }

    private void withRepository(Consumer<StoryRepository> check) {
        TestDatabase.use(database -> {
            new SchemaMigrator(database).migrate(); // a second start of the app must change nothing
            Accounts accounts = new Accounts(database, InstantSource.system());
            accounts.createFirstUsers("123456");
            owner = accounts.findAll().get(0).id();
            check.accept(new PostgresStoryRepository(database));
        });
    }

    private StoryBatch batch(String idea) {
        Idea saved = Idea.by(owner, idea);
        return StoryBatch.rank(saved, List.of(story(saved, "One", 9), story(saved, "Two", 5)));
    }

    private static ScoredStory story(Idea idea, String title, int mark) {
        return new ScoredStory(Story.writtenFor(idea, title, "logline", "body"),
                new Score(mark, mark, mark, true, "reason"));
    }
}
