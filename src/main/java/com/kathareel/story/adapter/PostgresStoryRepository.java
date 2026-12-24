package com.kathareel.story.adapter;

import com.kathareel.database.Database;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Keeps story batches in PostgreSQL. See resources/db for the tables. */
public final class PostgresStoryRepository implements StoryRepository {

    private static final String SELECT_BATCH = """
            SELECT b.id, b.selected_story_id, i.id AS idea_id, i.owner_id, i.text
            FROM story_batches b JOIN ideas i ON i.id = b.idea_id
            """;

    private final Database database;

    public PostgresStoryRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(StoryBatch batch) {
        database.inTransaction(connection -> {
            insertIdea(connection, batch.idea());
            insertBatch(connection, batch);
            insertStories(connection, batch);
            updatePick(connection, batch);
            return null;
        });
    }

    @Override
    public Optional<StoryBatch> find(UUID batchId) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(SELECT_BATCH + "WHERE b.id = ?")) {
                query.setObject(1, batchId);
                return readBatches(connection, query).stream().findFirst();
            }
        });
    }

    @Override
    public List<StoryBatch> findRecent(UUID ownerId, int limit) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    SELECT_BATCH + "WHERE i.owner_id = ? ORDER BY b.created_at DESC LIMIT ?")) {
                query.setObject(1, ownerId);
                query.setInt(2, limit);
                return readBatches(connection, query);
            }
        });
    }

    private static void insertIdea(Connection connection, Idea idea) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO ideas (id, owner_id, text) VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING")) {
            insert.setObject(1, idea.id());
            insert.setObject(2, idea.ownerId());
            insert.setString(3, idea.text());
            insert.executeUpdate();
        }
    }

    private static void insertBatch(Connection connection, StoryBatch batch) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO story_batches (id, idea_id) VALUES (?, ?) ON CONFLICT (id) DO NOTHING")) {
            insert.setObject(1, batch.id());
            insert.setObject(2, batch.idea().id());
            insert.executeUpdate();
        }
    }

    private static void insertStories(Connection connection, StoryBatch batch) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO stories
                    (id, batch_id, position, title, logline, body, hook, arc, idea_fit, safe, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING""")) {
            int position = 1;
            for (ScoredStory scored : batch.stories()) {
                Story story = scored.story();
                Score score = scored.score();
                insert.setObject(1, story.id());
                insert.setObject(2, batch.id());
                insert.setInt(3, position++);
                insert.setString(4, story.title());
                insert.setString(5, story.logline());
                insert.setString(6, story.body());
                insert.setInt(7, score.hook());
                insert.setInt(8, score.arc());
                insert.setInt(9, score.ideaFit());
                insert.setBoolean(10, score.safe());
                insert.setString(11, score.reason());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static void updatePick(Connection connection, StoryBatch batch) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE story_batches SET selected_story_id = ? WHERE id = ?")) {
            update.setObject(1, batch.selectedStoryId());
            update.setObject(2, batch.id());
            update.executeUpdate();
        }
    }

    private static List<StoryBatch> readBatches(Connection connection, PreparedStatement query) throws SQLException {
        List<StoryBatch> batches = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                UUID batchId = row.getObject("id", UUID.class);
                Idea idea = new Idea(row.getObject("idea_id", UUID.class),
                        row.getObject("owner_id", UUID.class), row.getString("text"));
                batches.add(new StoryBatch(batchId, idea, readStories(connection, batchId, idea),
                        row.getObject("selected_story_id", UUID.class)));
            }
        }
        return batches;
    }

    private static List<ScoredStory> readStories(Connection connection, UUID batchId, Idea idea) throws SQLException {
        List<ScoredStory> stories = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT * FROM stories WHERE batch_id = ? ORDER BY position")) {
            query.setObject(1, batchId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    stories.add(new ScoredStory(
                            new Story(row.getObject("id", UUID.class), idea.id(), row.getString("title"),
                                    row.getString("logline"), row.getString("body")),
                            new Score(row.getInt("hook"), row.getInt("arc"), row.getInt("idea_fit"),
                                    row.getBoolean("safe"), row.getString("reason"))));
                }
            }
        }
        return stories;
    }
}
