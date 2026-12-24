package com.kathareel.voice.adapter;

import com.kathareel.database.Database;
import com.kathareel.voice.application.VoiceRepository;
import com.kathareel.voice.domain.Recording;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps voices and recordings in PostgreSQL. */
public final class PostgresVoiceRepository implements VoiceRepository {

    private final Database database;

    public PostgresVoiceRepository(Database database) {
        this.database = database;
    }

    @Override
    public Map<String, String> findRoles(UUID storyId) {
        return database.inTransaction(connection -> {
            Map<String, String> roles = new LinkedHashMap<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT speaker, voice FROM voice_roles WHERE story_id = ? ORDER BY speaker")) {
                query.setObject(1, storyId);
                try (ResultSet row = query.executeQuery()) {
                    while (row.next()) {
                        roles.put(row.getString("speaker"), row.getString("voice"));
                    }
                }
            }
            return roles;
        });
    }

    @Override
    public void saveRoles(UUID storyId, Map<String, String> voiceIdBySpeaker) {
        database.inTransaction(connection -> {
            try (PreparedStatement save = connection.prepareStatement("""
                    INSERT INTO voice_roles (story_id, speaker, voice) VALUES (?, ?, ?)
                    ON CONFLICT (story_id, speaker) DO UPDATE SET voice = excluded.voice""")) {
                for (Map.Entry<String, String> role : voiceIdBySpeaker.entrySet()) {
                    save.setObject(1, storyId);
                    save.setString(2, role.getKey());
                    save.setString(3, role.getValue());
                    save.addBatch();
                }
                return save.executeBatch();
            }
        });
    }

    @Override
    public void save(Recording recording) {
        database.inTransaction(connection -> {
            try (PreparedStatement save = connection.prepareStatement("""
                    INSERT INTO recordings (shot_id, audio, milliseconds, line, voice) VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (shot_id) DO UPDATE SET
                        audio = excluded.audio, milliseconds = excluded.milliseconds,
                        line = excluded.line, voice = excluded.voice, recorded_at = now()""")) {
                save.setObject(1, recording.shotId());
                save.setString(2, recording.audio());
                save.setInt(3, recording.milliseconds());
                save.setString(4, recording.text());
                save.setString(5, recording.voiceId());
                return save.executeUpdate();
            }
        });
    }

    @Override
    public List<Recording> findByShots(List<UUID> shotIds) {
        return database.inTransaction(connection -> {
            List<Recording> recordings = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM recordings WHERE shot_id = ANY (?)")) {
                query.setArray(1, connection.createArrayOf("uuid", shotIds.toArray()));
                try (ResultSet row = query.executeQuery()) {
                    while (row.next()) {
                        recordings.add(new Recording(row.getObject("shot_id", UUID.class), row.getString("audio"),
                                row.getInt("milliseconds"), row.getString("line"), row.getString("voice")));
                    }
                }
            }
            return recordings;
        });
    }
}
