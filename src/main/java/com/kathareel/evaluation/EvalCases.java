package com.kathareel.evaluation;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * The fixed inputs of every eval run, from resources/evals/cases.json.
 *
 * @param ideas   ideas that go through all writing agents
 * @param blocked texts that the guardrails must stop
 * @param allowed harmless texts that the guardrails must let through
 */
record EvalCases(List<IdeaCase> ideas, List<String> blocked, List<String> allowed) {

    static EvalCases load() {
        try (InputStream file = EvalCases.class.getResourceAsStream("/evals/cases.json")) {
            if (file == null) {
                throw new IllegalStateException("Missing file resources/evals/cases.json");
            }
            return new ObjectMapper().readValue(file, EvalCases.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the eval cases", e);
        }
    }

    /** @param mustMention a name that every good result keeps */
    record IdeaCase(String idea, String mustMention) {
    }
}
