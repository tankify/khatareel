package com.kathareel.episode.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/** Measures how much of a text was copied from another, by counting the four-word phrases they share. */
public final class CopyCheck {

    private static final int PHRASE_LENGTH = 4;
    private static final Pattern NOT_A_WORD = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");

    private final Set<String> sourcePhrases;

    public CopyCheck(String source) {
        this.sourcePhrases = new HashSet<>(phrases(source));
    }

    /** The share of the text's phrases found in the source: 0 means none, 1 means all. */
    public double copiedShare(String text) {
        List<String> phrases = phrases(text);
        if (phrases.isEmpty()) {
            return 0;
        }
        long copied = phrases.stream().filter(sourcePhrases::contains).count();
        return (double) copied / phrases.size();
    }

    private static List<String> phrases(String text) {
        List<String> words = NOT_A_WORD.splitAsStream(text.toLowerCase(Locale.ROOT))
                .filter(word -> !word.isEmpty())
                .toList();
        return IntStream.rangeClosed(0, words.size() - PHRASE_LENGTH)
                .mapToObj(start -> String.join(" ", words.subList(start, start + PHRASE_LENGTH)))
                .toList();
    }
}
