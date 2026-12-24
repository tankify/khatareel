package com.kathareel.episode.adapter;

import com.kathareel.database.Database;
import com.kathareel.episode.application.EpisodeRepository;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Keeps episode outlines in PostgreSQL. */
public final class PostgresEpisodeRepository implements EpisodeRepository {

    private final Database database;

    public PostgresEpisodeRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(EpisodePlan plan) {
        database.inTransaction(connection -> {
            removeEpisodesNotIn(connection, plan);
            saveEpisodes(connection, plan);
            return null;
        });
    }

    @Override
    public Optional<EpisodePlan> findByStory(UUID storyId) {
        return findPlan("story_id = ?", storyId);
    }

    @Override
    public Optional<EpisodePlan> findByEpisode(UUID episodeId) {
        return findPlan("story_id = (SELECT story_id FROM episodes WHERE id = ?)", episodeId);
    }

    private Optional<EpisodePlan> findPlan(String condition, UUID id) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT story_id, id, number, title, summary, cliffhanger FROM episodes WHERE "
                            + condition + " ORDER BY number")) {
                query.setObject(1, id);
                return readPlan(query);
            }
        });
    }

    private static void removeEpisodesNotIn(Connection connection, EpisodePlan plan) throws SQLException {
        Object[] keptIds = plan.episodes().stream().map(Episode::id).toArray();
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM episodes WHERE story_id = ? AND id <> ALL (?)")) {
            delete.setObject(1, plan.storyId());
            delete.setArray(2, connection.createArrayOf("uuid", keptIds));
            delete.executeUpdate();
        }
    }

    private static void saveEpisodes(Connection connection, EpisodePlan plan) throws SQLException {
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO episodes (id, story_id, number, title, summary, cliffhanger)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    title = excluded.title,
                    summary = excluded.summary,
                    cliffhanger = excluded.cliffhanger,
                    updated_at = now()""")) {
            for (Episode episode : plan.episodes()) {
                save.setObject(1, episode.id());
                save.setObject(2, plan.storyId());
                save.setInt(3, episode.number());
                save.setString(4, episode.title());
                save.setString(5, episode.summary());
                save.setString(6, episode.cliffhanger());
                save.addBatch();
            }
            save.executeBatch();
        }
    }

    private static Optional<EpisodePlan> readPlan(PreparedStatement query) throws SQLException {
        UUID storyId = null;
        List<Episode> episodes = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                storyId = row.getObject("story_id", UUID.class);
                episodes.add(new Episode(row.getObject("id", UUID.class), row.getInt("number"),
                        row.getString("title"), row.getString("summary"), row.getString("cliffhanger")));
            }
        }
        return episodes.isEmpty() ? Optional.empty() : Optional.of(new EpisodePlan(storyId, episodes));
    }
}
