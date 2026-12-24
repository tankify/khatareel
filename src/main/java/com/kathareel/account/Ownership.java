package com.kathareel.account;

import com.kathareel.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;
import java.util.UUID;

/**
 * Knows whose everything is. A request names things in fields such as "episodeId"; each kind of field has one query
 * here that finds the owner. A field without a query is refused, so a new feature cannot forget this check.
 */
final class Ownership {

    /** Not a thing that belongs to anyone: all people choose from the same voices. */
    private static final String SHARED = "";

    private static final String IDEA_OF_STORY =
            " JOIN story_batches b ON b.id = t.batch_id JOIN ideas i ON i.id = b.idea_id";
    private static final String IDEA_OF_EPISODE = " JOIN stories t ON t.id = e.story_id" + IDEA_OF_STORY;
    private static final String IDEA_OF_SHOT =
            " JOIN scenes c ON c.id = s.scene_id JOIN episodes e ON e.id = c.episode_id" + IDEA_OF_EPISODE;
    private static final String IDEA_OF_ASSET = " JOIN stories t ON t.id = a.story_id" + IDEA_OF_STORY;

    private static final Map<String, String> OWNER_QUERIES = Map.of(
            "batchId", "SELECT i.owner_id FROM story_batches b JOIN ideas i ON i.id = b.idea_id WHERE b.id = ?",
            "storyId", "SELECT i.owner_id FROM stories t" + IDEA_OF_STORY + " WHERE t.id = ?",
            "episodeId", "SELECT i.owner_id FROM episodes e" + IDEA_OF_EPISODE + " WHERE e.id = ?",
            "shotId", "SELECT i.owner_id FROM shots s" + IDEA_OF_SHOT + " WHERE s.id = ?",
            "assetId", "SELECT i.owner_id FROM assets a" + IDEA_OF_ASSET + " WHERE a.id = ?",
            "jobId", "SELECT u.id FROM jobs j JOIN users u ON u.name = j.created_by WHERE j.id = ?",
            "voiceId", SHARED);

    /** The same file can be saved only once, but it can be a look or a shot, a voice or a video. */
    private static final String OWNER_OF_FILE = """
            SELECT i.owner_id FROM asset_versions v JOIN assets a ON a.id = v.asset_id %s WHERE v.picture = ?
            UNION ALL SELECT i.owner_id FROM frames f JOIN shots s ON s.id = f.shot_id %s WHERE f.picture = ?
            UNION ALL SELECT i.owner_id FROM recordings r JOIN shots s ON s.id = r.shot_id %s WHERE r.audio = ?
            UNION ALL SELECT i.owner_id FROM videos o JOIN episodes e ON e.id = o.episode_id %s WHERE o.file = ?
            """.formatted(IDEA_OF_ASSET, IDEA_OF_SHOT, IDEA_OF_SHOT, IDEA_OF_EPISODE);
    private static final int PLACES_OF_A_FILE = 4;

    private final Database database;

    Ownership(Database database) {
        this.database = database;
    }

    /** @param field the name of the field that holds the ID, such as "episodeId" */
    boolean owns(UUID userId, String field, String id) {
        String query = OWNER_QUERIES.get(field);
        if (query == null) {
            throw new IllegalStateException("Nobody has said who owns a " + field + ". Add it to Ownership.");
        }
        return query.equals(SHARED) || isOwner(userId, query, UUID.fromString(id), 1);
    }

    boolean ownsFile(UUID userId, String name) {
        return isOwner(userId, OWNER_OF_FILE, name, PLACES_OF_A_FILE);
    }

    private boolean isOwner(UUID userId, String query, Object value, int times) {
        return database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(query)) {
                for (int i = 1; i <= times; i++) {
                    statement.setObject(i, value);
                }
                try (ResultSet row = statement.executeQuery()) {
                    while (row.next()) {
                        if (userId.equals(row.getObject(1, UUID.class))) {
                            return true;
                        }
                    }
                    return false;
                }
            }
        });
    }
}
