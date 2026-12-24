package com.kathareel.picture.application;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Replaces people's names with a description, such as "the boy in the blue cap".
 * An image model does not know who Yuvraj is, and must not draw a real person because of a name.
 */
public final class NameMask {

    private final Map<String, String> labels = new HashMap<>();
    private final Pattern names;

    /** @param labelsByName each name, and every short form of it, with the words to use instead */
    public NameMask(Map<String, String> labelsByName) {
        labelsByName.forEach((name, label) -> labels.put(name.toLowerCase(Locale.ROOT), label));
        List<String> longestFirst = labelsByName.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        String anyName = longestFirst.stream().map(Pattern::quote).collect(Collectors.joining("|"));
        this.names = anyName.isEmpty() ? null : Pattern.compile(
                "(?<![\\p{L}\\p{N}])(?:" + anyName + ")(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    public String hide(String text) {
        return names == null ? text : names.matcher(text).replaceAll(match ->
                Matcher.quoteReplacement(labels.get(match.group().toLowerCase(Locale.ROOT))));
    }

    public boolean findsNameIn(String text) {
        return names != null && names.matcher(text).find();
    }
}
