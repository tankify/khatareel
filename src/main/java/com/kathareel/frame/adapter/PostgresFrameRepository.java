package com.kathareel.frame.adapter;

import com.kathareel.database.Database;
import com.kathareel.frame.application.FrameRepository;
import com.kathareel.frame.domain.Frame;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Records frames, and which asset versions each one used, in PostgreSQL. */
public final class PostgresFrameRepository implements FrameRepository {

    private final Database database;

    public PostgresFrameRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Frame frame) {
        database.inTransaction(connection -> {
            saveFrame(connection, frame);
            replaceAssets(connection, frame);
            return null;
        });
    }

    @Override
    public List<Frame> findByShots(List<UUID> shotIds) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT f.shot_id, f.picture, f.prompt, f.seed,
                           ARRAY(SELECT asset_version_id FROM frame_assets a WHERE a.shot_id = f.shot_id) AS used
                    FROM frames f WHERE f.shot_id = ANY (?)""")) {
                query.setArray(1, connection.createArrayOf("uuid", shotIds.toArray()));
                return readFrames(query);
            }
        });
    }

    private static void saveFrame(Connection connection, Frame frame) throws SQLException {
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO frames (shot_id, picture, prompt, seed) VALUES (?, ?, ?, ?)
                ON CONFLICT (shot_id) DO UPDATE SET
                    picture = excluded.picture, prompt = excluded.prompt,
                    seed = excluded.seed, drawn_at = now()""")) {
            save.setObject(1, frame.shotId());
            save.setString(2, frame.picture());
            save.setString(3, frame.prompt());
            save.setLong(4, frame.seed());
            save.executeUpdate();
        }
    }

    private static void replaceAssets(Connection connection, Frame frame) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM frame_assets WHERE shot_id = ?")) {
            delete.setObject(1, frame.shotId());
            delete.executeUpdate();
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO frame_assets (shot_id, asset_version_id) VALUES (?, ?)")) {
            for (UUID versionId : frame.assetVersionIds()) {
                insert.setObject(1, frame.shotId());
                insert.setObject(2, versionId);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static List<Frame> readFrames(PreparedStatement query) throws SQLException {
        List<Frame> frames = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                frames.add(new Frame(row.getObject("shot_id", UUID.class), row.getString("picture"),
                        row.getString("prompt"), row.getLong("seed"),
                        Set.of((UUID[]) row.getArray("used").getArray())));
            }
        }
        return frames;
    }
}
