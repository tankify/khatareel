package com.kathareel.screenplay.domain;

import java.util.List;
import java.util.UUID;

/**
 * One moment the camera sees. Pictures, voice and video are all made from this.
 *
 * @param action     what we see
 * @param characters who is in the picture
 * @param speaker    who says the line: one of the characters or the narrator; empty when nobody speaks
 * @param line       the spoken words; empty when nobody speaks
 * @param emotion    how the shot feels, and how the line is said
 */
public record Shot(UUID id, int number, String action, List<String> characters,
                   String speaker, String line, String emotion, int seconds) {

    public static final String NARRATOR = "Narrator";
    public static final int MIN_SECONDS = 2;
    public static final int MAX_SECONDS = 8;
    /** A clear, unhurried speaking speed. */
    private static final double WORDS_PER_SECOND = 2.5;

    public Shot {
        action = clean(action);
        speaker = clean(speaker);
        line = clean(line);
        emotion = clean(emotion);
        characters = characters == null ? List.of() : characters.stream().map(String::strip).distinct().toList();
        if (action.isEmpty()) {
            throw new IllegalArgumentException("Shot " + number + " needs an action: what do we see?");
        }
        if (line.isEmpty() != speaker.isEmpty()) {
            throw new IllegalArgumentException("Shot " + number + " needs both a speaker and a line, or neither.");
        }
        speaker = requireKnownSpeaker(number, speaker, characters);
        if (seconds < MIN_SECONDS || seconds > MAX_SECONDS) {
            throw new IllegalArgumentException("Shot " + number + " must last from " + MIN_SECONDS + " to "
                    + MAX_SECONDS + " seconds.");
        }
        if (seconds < secondsToSay(line)) {
            throw new IllegalArgumentException("The line in shot " + number + " needs " + secondsToSay(line)
                    + " seconds to say. Shorten it or make the shot longer.");
        }
    }

    /** How long a line takes to say. This is what keeps voice and picture in step. */
    public static int secondsToSay(String line) {
        String words = clean(line);
        return words.isEmpty() ? 0 : (int) Math.ceil(words.split("\\s+").length / WORDS_PER_SECOND);
    }

    boolean canBeShorter() {
        return seconds > Math.max(MIN_SECONDS, secondsToSay(line));
    }

    boolean canBeLonger() {
        return seconds < MAX_SECONDS;
    }

    Shot withSeconds(int newSeconds) {
        return new Shot(id, number, action, characters, speaker, line, emotion, newSeconds);
    }

    private static String requireKnownSpeaker(int number, String speaker, List<String> characters) {
        if (speaker.isEmpty() || speaker.equalsIgnoreCase(NARRATOR)) {
            return speaker.isEmpty() ? "" : NARRATOR;
        }
        return characters.stream().filter(speaker::equalsIgnoreCase).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(speaker + " speaks in shot " + number
                        + " but is not one of its characters."));
    }

    private static String clean(String text) {
        return text == null ? "" : text.strip();
    }
}
