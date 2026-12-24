package com.kathareel.screenplay.domain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Checks that an episode can be understood by listening. The pictures stand still, so without enough narration
 * people see strangers saying single sentences and miss the story.
 *
 * @param minWords   the fewest spoken words that can carry an episode of this length
 * @param checkNames false when lines and names may be written in different scripts, so names cannot be compared
 */
public record Storytelling(int minWords, boolean checkNames) {

    private static final int MAX_SILENT_SHOTS = 2;
    private static final int MIN_WORDS_IN_OPENING = 8;
    /** Titles do not introduce anyone: "the coach" could be any coach. */
    private static final List<String> TITLES = List.of("the", "mr", "mrs", "ms", "dr", "sir", "coach", "uncle", "aunt");

    /** @throws IllegalArgumentException naming every broken rule at once, so that one correction can fix them all */
    public void check(List<Shot> shots) {
        List<String> problems = new ArrayList<>();
        Shot opening = shots.get(0);
        if (!isNarrated(opening) || wordCount(opening.line()) < MIN_WORDS_IN_OPENING) {
            problems.add("Shot 1 must be a Narrator line of at least " + MIN_WORDS_IN_OPENING
                    + " words that says where we are, who the hero is and what the hero wants.");
        }
        int words = shots.stream().mapToInt(shot -> wordCount(shot.line())).sum();
        if (words < minWords) {
            problems.add("The episode has only " + words + " spoken words, so nobody can follow the story."
                    + " Write at least " + minWords + ", most of them for the Narrator.");
        }
        long silent = shots.stream().filter(shot -> shot.line().isEmpty()).count();
        if (silent > MAX_SILENT_SHOTS) {
            problems.add(silent + " shots have no line. At most " + MAX_SILENT_SHOTS + " may be silent.");
        }
        if (shots.get(shots.size() - 1).line().isEmpty()) {
            problems.add("The last shot needs a line that ends the episode.");
        }
        if (checkNames) {
            problems.addAll(strangersIn(shots));
        }
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", problems));
        }
    }

    /** Everyone must be named by the Narrator before they speak for the first time. */
    private static List<String> strangersIn(List<Shot> shots) {
        List<String> problems = new ArrayList<>();
        List<String> known = new ArrayList<>();
        StringBuilder told = new StringBuilder();
        for (Shot shot : shots) {
            if (isNarrated(shot)) {
                told.append(' ').append(shot.line());
            } else if (!shot.line().isEmpty() && !known.contains(shot.speaker())) {
                known.add(shot.speaker());
                if (!isNamedIn(told.toString(), shot.speaker())) {
                    problems.add(shot.speaker() + " speaks in shot " + shot.number() + " before the Narrator has"
                            + " introduced them. In an earlier shot the Narrator must say the name " + shot.speaker()
                            + " and who that is.");
                }
            }
        }
        return problems;
    }

    /** One part of the name is enough: "Sachin" introduces "Sachin Tendulkar". */
    private static boolean isNamedIn(String text, String name) {
        List<String> parts = Arrays.stream(name.split("[\\s.]+"))
                .filter(part -> !part.isEmpty() && !TITLES.contains(part.toLowerCase(Locale.ROOT)))
                .toList();
        return (parts.isEmpty() ? List.of(name) : parts).stream()
                .anyMatch(part -> Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(part) + "(?![\\p{L}\\p{N}])",
                        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find());
    }

    private static boolean isNarrated(Shot shot) {
        return shot.speaker().equals(Shot.NARRATOR);
    }

    private static int wordCount(String line) {
        return line.isEmpty() ? 0 : line.split("\\s+").length;
    }
}
