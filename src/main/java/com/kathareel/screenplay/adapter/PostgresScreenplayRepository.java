package com.kathareel.screenplay.adapter;

import com.kathareel.database.Database;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.domain.Scene;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Keeps screenplays in PostgreSQL. */
public final class PostgresScreenplayRepository implements ScreenplayRepository {

    private final Database database;

    public PostgresScreenplayRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Screenplay screenplay) {
        database.inTransaction(connection -> {
            removeScenesNotIn(connection, screenplay);
            for (Scene scene : screenplay.scenes()) {
                saveScene(connection, screenplay.episodeId(), scene);
                saveShots(connection, scene);
            }
            return null;
        });
    }

    @Override
    public Optional<Screenplay> findByEpisode(UUID episodeId) {
        return database.inTransaction(connection -> {
            List<Scene> scenes = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT id, number, place, time_of_day FROM scenes WHERE episode_id = ? ORDER BY number")) {
                query.setObject(1, episodeId);
                try (ResultSet row = query.executeQuery()) {
                    while (row.next()) {
                        UUID sceneId = row.getObject("id", UUID.class);
                        scenes.add(new Scene(sceneId, row.getInt("number"), row.getString("place"),
                                row.getString("time_of_day"), readShots(connection, sceneId)));
                    }
                }
            }
            return scenes.isEmpty() ? Optional.empty() : Optional.of(new Screenplay(episodeId, scenes));
        });
    }

    private static void removeScenesNotIn(Connection connection, Screenplay screenplay) throws SQLException {
        Object[] keptIds = screenplay.scenes().stream().map(Scene::id).toArray();
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM scenes WHERE episode_id = ? AND id <> ALL (?)")) {
            delete.setObject(1, screenplay.episodeId());
            delete.setArray(2, connection.createArrayOf("uuid", keptIds));
            delete.executeUpdate();
        }
    }

    private static void saveScene(Connection connection, UUID episodeId, Scene scene) throws SQLException {
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO scenes (id, episode_id, number, place, time_of_day) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET place = excluded.place, time_of_day = excluded.time_of_day""")) {
            save.setObject(1, scene.id());
            save.setObject(2, episodeId);
            save.setInt(3, scene.number());
            save.setString(4, scene.place());
            save.setString(5, scene.timeOfDay());
            save.executeUpdate();
        }
    }

    private static void saveShots(Connection connection, Scene scene) throws SQLException {
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO shots (id, scene_id, number, action, characters, speaker, line, emotion, seconds)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    action = excluded.action,
                    characters = excluded.characters,
                    speaker = excluded.speaker,
                    line = excluded.line,
                    emotion = excluded.emotion,
                    seconds = excluded.seconds,
                    updated_at = now()""")) {
            for (Shot shot : scene.shots()) {
                save.setObject(1, shot.id());
                save.setObject(2, scene.id());
                save.setInt(3, shot.number());
                save.setString(4, shot.action());
                save.setArray(5, connection.createArrayOf("text", shot.characters().toArray()));
                save.setString(6, shot.speaker());
                save.setString(7, shot.line());
                save.setString(8, shot.emotion());
                save.setInt(9, shot.seconds());
                save.addBatch();
            }
            save.executeBatch();
        }
    }

    private static List<Shot> readShots(Connection connection, UUID sceneId) throws SQLException {
        List<Shot> shots = new ArrayList<>();
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT * FROM shots WHERE scene_id = ? ORDER BY number")) {
            query.setObject(1, sceneId);
            try (ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    shots.add(new Shot(row.getObject("id", UUID.class), row.getInt("number"), row.getString("action"),
                            List.of((String[]) row.getArray("characters").getArray()), row.getString("speaker"),
                            row.getString("line"), row.getString("emotion"), row.getInt("seconds")));
                }
            }
        }
        return shots;
    }
}
