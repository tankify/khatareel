package com.kathareel.account;

import com.kathareel.database.Database;
import com.kathareel.web.Role;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** People and their sessions in PostgreSQL. It sees only hashes, never a password or a session token. */
final class AccountRepository {

    private final Database database;

    AccountRepository(Database database) {
        this.database = database;
    }

    /** Adds the person, or updates the role and password of the one with the same ID. */
    void save(User user) {
        database.inTransaction(connection -> {
            try (PreparedStatement save = connection.prepareStatement("""
                    INSERT INTO users (id, name, role, password_hash, starting_password) VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET role = excluded.role, password_hash = excluded.password_hash,
                        starting_password = excluded.starting_password""")) {
                save.setObject(1, user.id());
                save.setString(2, user.name());
                save.setString(3, user.role().name());
                save.setString(4, user.passwordHash());
                save.setBoolean(5, user.startingPassword());
                return save.executeUpdate();
            }
        });
    }

    List<User> findAll() {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement("SELECT * FROM users ORDER BY lower(name)")) {
                return readUsers(query);
            }
        });
    }

    Optional<User> findByName(String name) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM users WHERE lower(name) = lower(?)")) {
                query.setString(1, name.strip());
                return readUsers(query).stream().findFirst();
            }
        });
    }

    Optional<User> findBySession(String tokenHash, Instant now) {
        return database.inTransaction(connection -> {
            try (PreparedStatement query = connection.prepareStatement("""
                    SELECT u.* FROM users u JOIN sessions s ON s.user_id = u.id
                    WHERE s.token_hash = ? AND s.expires_at > ?""")) {
                query.setString(1, tokenHash);
                query.setObject(2, now.atOffset(ZoneOffset.UTC));
                return readUsers(query).stream().findFirst();
            }
        });
    }

    void saveSession(String tokenHash, UUID userId, Instant expiresAt) {
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO sessions (token_hash, user_id, expires_at) VALUES (?, ?, ?)")) {
                insert.setString(1, tokenHash);
                insert.setObject(2, userId);
                insert.setObject(3, expiresAt.atOffset(ZoneOffset.UTC));
                return insert.executeUpdate();
            }
        });
    }

    void extendSession(String tokenHash, Instant now, Instant expiresAt) {
        database.inTransaction(connection -> {
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE sessions SET expires_at = ? WHERE token_hash = ? AND expires_at > ?")) {
                update.setObject(1, expiresAt.atOffset(ZoneOffset.UTC));
                update.setString(2, tokenHash);
                update.setObject(3, now.atOffset(ZoneOffset.UTC));
                return update.executeUpdate();
            }
        });
    }

    void deleteAllSessions() {
        database.inTransaction(connection -> {
            try (PreparedStatement delete = connection.prepareStatement("DELETE FROM sessions")) {
                return delete.executeUpdate();
            }
        });
    }

    void deleteSession(String tokenHash) {
        change("DELETE FROM sessions WHERE token_hash = ?", tokenHash);
    }

    /** Signs a person out everywhere. */
    void deleteSessionsOf(UUID userId) {
        change("DELETE FROM sessions WHERE user_id = ?", userId);
    }

    void deleteSessionsBefore(Instant now) {
        change("DELETE FROM sessions WHERE expires_at <= ?", now.atOffset(ZoneOffset.UTC));
    }

    void giveIdeasWithoutOwnerTo(UUID userId) {
        change("UPDATE ideas SET owner_id = ? WHERE owner_id IS NULL", userId);
    }

    private void change(String sql, Object value) {
        database.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, value);
                return statement.executeUpdate();
            }
        });
    }

    private static List<User> readUsers(PreparedStatement query) throws SQLException {
        List<User> users = new ArrayList<>();
        try (ResultSet row = query.executeQuery()) {
            while (row.next()) {
                users.add(new User(row.getObject("id", UUID.class), row.getString("name"),
                        Role.valueOf(row.getString("role")), row.getString("password_hash"),
                        row.getBoolean("starting_password")));
            }
        }
        return users;
    }
}
