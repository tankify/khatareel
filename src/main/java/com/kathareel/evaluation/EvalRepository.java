package com.kathareel.evaluation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.database.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/** Keeps the result of every eval run, so that runs can be compared. */
public final class EvalRepository {

    private static final int RECENT_LIMIT = 10;

    private final ObjectMapper json = new ObjectMapper();
    private final Database database;

    public EvalRepository(Database database) {
        this.database = database;
    }

    void save(String model, List<EvalCheck> checks) {
        String results = write(checks);
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO eval_runs (model, passed, total, results) VALUES (?, ?, ?, ?::jsonb)")) {
                insert.setString(1, model);
                insert.setLong(2, checks.stream().filter(EvalCheck::passed).count());
                insert.setInt(3, checks.size());
                insert.setString(4, results);
                return insert.executeUpdate();
            }
        });
    }

    /** Newest first. */
    public List<EvalRun> findRecent() {
        return database.inTransaction(connection -> {
            List<EvalRun> runs = new ArrayList<>();
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT * FROM eval_runs ORDER BY id DESC LIMIT " + RECENT_LIMIT);
                    ResultSet row = query.executeQuery()) {
                while (row.next()) {
                    runs.add(new EvalRun(row.getString("created_at"), row.getString("model"), row.getInt("passed"),
                            row.getInt("total"), read(row.getString("results"))));
                }
            }
            return runs;
        });
    }

    private String write(List<EvalCheck> checks) {
        try {
            return json.writeValueAsString(checks);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The eval results cannot be saved", e);
        }
    }

    private List<EvalCheck> read(String results) {
        try {
            return json.readValue(results, new TypeReference<>() { });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Saved eval results cannot be read", e);
        }
    }

    public record EvalRun(String createdAt, String model, int passed, int total, List<EvalCheck> checks) {
    }
}
