package com.kathareel.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/** Collects the answers and scores of one run. */
final class EvalReport {

    private final List<EvalCheck> checks = new ArrayList<>();
    private final List<Double> storyScores = new ArrayList<>();
    private final List<Double> listeningScores = new ArrayList<>();
    private int skipped;

    void check(String name, boolean passed, String details) {
        checks.add(new EvalCheck(name, passed, details));
    }

    void addStoryScore(double score) {
        storyScores.add(score);
    }

    void addListeningScore(double score) {
        listeningScores.add(score);
    }

    /** The model was too busy for this case. That says nothing about quality, so it is not a failure. */
    void skipCase() {
        skipped++;
    }

    List<EvalCheck> checks() {
        return List.copyOf(checks);
    }

    int skipped() {
        return skipped;
    }

    Double averageStoryScore() {
        return average(storyScores);
    }

    Double averageListeningScore() {
        return average(listeningScores);
    }

    /** Removes the answers of a case that is tried again or skipped, so that no case counts twice. */
    Mark mark() {
        return new Mark(checks.size(), storyScores.size(), listeningScores.size());
    }

    void backTo(Mark mark) {
        shorten(checks, mark.checks());
        shorten(storyScores, mark.storyScores());
        shorten(listeningScores, mark.listeningScores());
    }

    private static void shorten(List<?> list, int size) {
        list.subList(size, list.size()).clear();
    }

    /** @return null when nothing was scored */
    private static Double average(List<Double> scores) {
        OptionalDouble average = scores.stream().mapToDouble(Double::doubleValue).average();
        return average.isPresent() ? Math.round(average.getAsDouble() * 10) / 10.0 : null;
    }

    record Mark(int checks, int storyScores, int listeningScores) {
    }
}
