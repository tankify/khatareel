package com.kathareel.evaluation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kathareel.database.Database;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Keeps the result of every eval run, so that runs can be compared. */
public final class EvalRepository {

    private static final int RECENT_LIMIT = 20;

    private final ObjectMapper json = new ObjectMapper();
    private final Database database;

    public EvalRepository(Database database) {
        this.database = database;
    }

    void save(EvalSize size, String model, Map<String, String> prompts, EvalReport report) {
        List<EvalCheck> checks = report.checks();
        String savedPrompts = write(prompts);
        String savedChecks = write(checks);
        database.inTransaction(connection -> {
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO eval_runs (size, model, prompts, skipped, story_score, listening_score,
                        passed, total, results)
                    VALUES (?, ?, ?::jsonb, ?, ?::numeric, ?::numeric, ?, ?, ?::jsonb)""")) {
                insert.setString(1, size.name());
                insert.setString(2, model);
                insert.setString(3, savedPrompts);
                insert.setInt(4, report.skipped());
                insert.setObject(5, report.averageStoryScore());
                insert.setObject(6, report.averageListeningScore());
                insert.setLong(7, checks.stream().filter(EvalCheck::passed).count());
                insert.setInt(8, checks.size());
                insert.setString(9, savedChecks);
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
                    runs.add(new EvalRun(row.getString("created_at"), EvalSize.valueOf(row.getString("size")),
                            row.getString("model"), read(row.getString("prompts"), new TypeReference<>() { }),
                            row.getInt("skipped"), toDouble(row.getBigDecimal("story_score")),
                            toDouble(row.getBigDecimal("listening_score")),
                            read(row.getString("results"), new TypeReference<>() { })));
                }
            }
            return runs;
        });
    }

    private static Double toDouble(BigDecimal number) {
        return number == null ? null : number.doubleValue();
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The eval results cannot be saved", e);
        }
    }

    private <T> T read(String text, TypeReference<T> type) {
        try {
            return json.readValue(text, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Saved eval results cannot be read", e);
        }
    }
}
