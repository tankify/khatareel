package com.kathareel.video.adapter;

import com.kathareel.database.Database;
import com.kathareel.video.application.VideoRepository;
import com.kathareel.video.domain.EpisodeVideo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;

/** Records videos in PostgreSQL. */
public final class PostgresVideoRepository implements VideoRepository {

    private final Database database;

    public PostgresVideoRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(EpisodeVideo video) {
        database.inTransaction(connection -> {
            try (PreparedStatement save = connection.prepareStatement("""
                    INSERT INTO videos (episode_id, file, milliseconds, fingerprint) VALUES (?, ?, ?, ?)
                    ON CONFLICT (episode_id) DO UPDATE SET
                        file = excluded.file, milliseconds = excluded.milliseconds,
                        fingerprint = excluded.fingerprint, made_at = now()""")) {
                save.setObject(1, video.episodeId());
                save.setString(2, video.file());
                save.setInt(3, video.milliseconds());
                save.setString(4, video.fingerprint());
                return save.executeUpdate();
            }
        });
    }

    @Override
    public Optional<EpisodeVideo> findByEpisode(UUID episodeId) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM videos WHERE episode_id = ?")) {
                query.setObject(1, episodeId);
                try (ResultSet row = query.executeQuery()) {
                    return row.next()
                            ? Optional.of(new EpisodeVideo(episodeId, row.getString("file"),
                                    row.getInt("milliseconds"), row.getString("fingerprint")))
                            : Optional.empty();
                }
            }
        });
    }
}
