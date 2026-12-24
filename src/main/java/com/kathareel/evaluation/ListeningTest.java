package com.kathareel.evaluation;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.PromptTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Asks the question that matters most: can someone follow the episode by listening? One model hears only the voices
 * and tells what it understood. It never sees the outline, and speakers are "Voice 1" and "Voice 2", because a
 * listener does not see names either. A second call compares that with what really happens.
 */
public final class ListeningTest {

    /** The highest score: hero, place, goal, events and ending were all understood. */
    static final int MAX_SCORE = 5;
    static final int PASS_SCORE = 4;

    private static final PromptTemplate LISTENER = PromptTemplate.load("listener-v1");
    private static final PromptTemplate CHECK = PromptTemplate.load("listening-check-v1");

    private final JsonModel model;

    public ListeningTest(JsonModel model) {
        this.model = model;
    }

    /** @param episode what really happens, for the comparison only */
    Result listen(List<SpokenLine> lines, String episode) {
        Understood understood = model.ask(LISTENER.fill(Map.of("lines", asHeard(lines))), Understood.class);
        Comparison comparison = model.ask(
                CHECK.fill(Map.of("episode", episode, "understood", understood.toString())), Comparison.class);
        return new Result(comparison.score(), comparison.missed() == null ? "" : comparison.missed().strip());
    }

    private static String asHeard(List<SpokenLine> lines) {
        List<String> speakers = new ArrayList<>();
        List<String> heard = new ArrayList<>();
        for (SpokenLine line : lines) {
            if (!speakers.contains(line.speaker())) {
                speakers.add(line.speaker());
            }
            heard.add("Voice " + (speakers.indexOf(line.speaker()) + 1) + ": " + line.words());
        }
        return String.join("\n", heard);
    }

    record SpokenLine(String speaker, String words) {

        /** Reads "speaker: words". */
        static SpokenLine parse(String text) {
            String[] parts = text.split(": ", 2);
            return new SpokenLine(parts[0], parts[1]);
        }
    }

    /** @param missed the most important thing that was not understood, or empty */
    record Result(int score, String missed) {

        boolean passed() {
            return score >= PASS_SCORE;
        }

        String details() {
            return score + " of " + MAX_SCORE + (missed.isEmpty() ? "" : ". Missed: " + missed);
        }
    }

    /** What the listener sends back. */
    record Understood(String hero, String place, String goal, String retelling, String ending,
                      List<String> confusing) {

        @Override
        public String toString() {
            return "Hero: " + hero + "\nPlace: " + place + "\nGoal: " + goal + "\nWhat happens: " + retelling
                    + "\nEnding: " + ending + "\nConfusing: " + confusing;
        }
    }

    /** The model answers yes or no; the code does the sum. */
    record Comparison(boolean hero, boolean place, boolean goal, boolean events, boolean ending, String missed) {

        int score() {
            return (int) Stream.of(hero, place, goal, events, ending).filter(understood -> understood).count();
        }
    }
}
