package com.kathareel.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The saved result of one run.
 *
 * @param prompts        a short code for the text of each prompt, to see which one changed
 * @param skipped        ideas that could not be tried because the model was busy
 * @param storyScore     the judge's average for the best stories, 1 to 10, or null
 * @param listeningScore how much a listener understood on average, 0 to 5, or null
 */
public record EvalRun(String createdAt, EvalSize size, String model, Map<String, String> prompts, int skipped,
                      Double storyScore, Double listeningScore, List<EvalCheck> checks) {

    /** The judge's marks move a little from run to run, even when nothing changed. */
    private static final double NOTABLE_STORY_CHANGE = 0.7;
    private static final double NOTABLE_LISTENING_CHANGE = 0.5;

    public int passed() {
        return (int) checks.stream().filter(EvalCheck::passed).count();
    }

    /** Can this run be compared with the other one? Only with the same ideas and the same model. */
    boolean isLike(EvalRun other) {
        return size == other.size && model.equals(other.model);
    }

    /** What is different from an earlier run, in sentences for people. */
    public List<String> changesSince(EvalRun earlier) {
        List<String> changes = new ArrayList<>();
        prompts.forEach((name, code) -> {
            if (!earlier.prompts.isEmpty() && !code.equals(earlier.prompts.get(name))) {
                changes.add("Changed prompt: " + name);
            }
        });
        describeScore(changes, "story score", earlier.storyScore, storyScore, NOTABLE_STORY_CHANGE);
        describeScore(changes, "listening score", earlier.listeningScore, listeningScore, NOTABLE_LISTENING_CHANGE);
        for (EvalCheck check : checks) {
            earlier.checks.stream()
                    .filter(old -> old.name().equals(check.name()) && old.passed() != check.passed())
                    .forEach(old -> changes.add((check.passed() ? "Now passes: " : "Now fails: ") + check.name()));
        }
        return changes;
    }

    private static void describeScore(List<String> changes, String name, Double before, Double now, double notable) {
        if (before != null && now != null && Math.abs(now - before) >= notable) {
            changes.add((now > before ? "Better " : "Worse ") + name + ": " + before + " to " + now);
        }
    }
}
