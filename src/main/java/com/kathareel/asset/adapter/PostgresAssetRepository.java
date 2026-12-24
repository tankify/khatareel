package com.kathareel.asset.adapter;

import com.kathareel.asset.application.AssetRepository;
import com.kathareel.asset.domain.Asset;
import com.kathareel.asset.domain.AssetType;
import com.kathareel.asset.domain.AssetVersion;
import com.kathareel.asset.domain.Cast;
import com.kathareel.database.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Keeps assets and all versions of their looks in PostgreSQL. */
public final class PostgresAssetRepository implements AssetRepository {

    private static final String SELECT_WITH_NEWEST_VERSION = """
            SELECT a.id, a.type, a.name, a.aliases,
                   v.id AS version_id, v.number, v.label, v.look, v.picture, v.locked
            FROM assets a
            JOIN asset_versions v ON v.asset_id = a.id
                AND v.number = (SELECT max(number) FROM asset_versions WHERE asset_id = a.id)
            """;

    private final Database database;

    public PostgresAssetRepository(Database database) {
        this.database = database;
    }

    @Override
    public void save(Cast cast) {
        database.inTransaction(connection -> {
            removeAssetsNotIn(connection, cast);
            int position = 1;
            for (Asset asset : cast.assets()) {
                saveAsset(connection, cast.storyId(), asset, position++);
                saveCurrentVersion(connection, asset);
            }
            return null;
        });
    }

    @Override
    public void saveVersion(Asset asset) {
        database.inTransaction(connection -> {
            saveCurrentVersion(connection, asset);
            return null;
        });
    }

    @Override
    public Cast findByStory(UUID storyId) {
        return new Cast(storyId, query("WHERE a.story_id = ? ORDER BY a.position", storyId));
    }

    @Override
    public Optional<Asset> find(UUID assetId) {
        return query("WHERE a.id = ?", assetId).stream().findFirst();
    }

    private static void removeAssetsNotIn(Connection connection, Cast cast) throws SQLException {
        Object[] keptIds = cast.assets().stream().map(Asset::id).toArray();
        try (PreparedStatement delete = connection.prepareStatement(
                "DELETE FROM assets WHERE story_id = ? AND id <> ALL (?)")) {
            delete.setObject(1, cast.storyId());
            delete.setArray(2, connection.createArrayOf("uuid", keptIds));
            delete.executeUpdate();
        }
    }

    private static void saveAsset(Connection connection, UUID storyId, Asset asset, int position) throws SQLException {
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO assets (id, story_id, type, name, aliases, position) VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET aliases = excluded.aliases, position = excluded.position""")) {
            save.setObject(1, asset.id());
            save.setObject(2, storyId);
            save.setString(3, asset.type().name());
            save.setString(4, asset.name());
            save.setArray(5, connection.createArrayOf("text", asset.aliases().toArray()));
            save.setInt(6, position);
            save.executeUpdate();
        }
    }

    private static void saveCurrentVersion(Connection connection, Asset asset) throws SQLException {
        AssetVersion version = asset.current();
        try (PreparedStatement save = connection.prepareStatement("""
                INSERT INTO asset_versions (id, asset_id, number, label, look, picture, locked)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    label = excluded.label, look = excluded.look,
                    picture = excluded.picture, locked = excluded.locked""")) {
            save.setObject(1, version.id());
            save.setObject(2, asset.id());
            save.setInt(3, version.number());
            save.setString(4, version.label());
            save.setString(5, version.look());
            save.setString(6, version.picture());
            save.setBoolean(7, version.locked());
            save.executeUpdate();
        }
    }

    private List<Asset> query(String condition, UUID id) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(SELECT_WITH_NEWEST_VERSION + condition)) {
                query.setObject(1, id);
                return readAssets(query);
            }
        });
    }

    private static List<Asset> readAssets(PreparedStatement query) throws SQLException {
        List<Asset> assets = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                AssetVersion version = new AssetVersion(row.getObject("version_id", UUID.class), row.getInt("number"),
                        row.getString("label"), row.getString("look"), row.getString("picture"),
                        row.getBoolean("locked"));
                assets.add(new Asset(row.getObject("id", UUID.class), AssetType.valueOf(row.getString("type")),
                        row.getString("name"), List.of((String[]) row.getArray("aliases").getArray()), version));
            }
        }
        return assets;
    }
}
