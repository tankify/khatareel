package com.kathareel.modelgateway.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A versioned prompt file from resources/prompts. A line with only "---" splits instructions from input. */
public final class PromptTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    private final String name;
    private final String instructions;
    private final String input;

    private PromptTemplate(String name, String instructions, String input) {
        this.name = name;
        this.instructions = instructions;
        this.input = input;
    }

    public static PromptTemplate load(String name) {
        String path = "/prompts/" + name + ".txt";
        try (InputStream file = PromptTemplate.class.getResourceAsStream(path)) {
            if (file == null) {
                throw new IllegalStateException("Prompt file not found: " + path);
            }
            String text = new String(file.readAllBytes(), StandardCharsets.UTF_8);
            String[] parts = text.split("\\R---\\R", 2);
            if (parts.length != 2) {
                throw new IllegalStateException("Prompt file needs a '---' line: " + path);
            }
            return new PromptTemplate(name, parts[0].strip(), parts[1].strip());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + path, e);
        }
    }

    /** A short code that changes whenever the text of the prompt changes. */
    public String fingerprint() {
        return Integer.toHexString((instructions + input).hashCode());
    }

    public Prompt fill(Map<String, String> values) {
        return new Prompt(name, replace(instructions, values), replace(input, values));
    }

    /** Replaces in one pass, so "{{...}}" typed by a creator is never treated as a placeholder. */
    private String replace(String text, Map<String, String> values) {
        return PLACEHOLDER.matcher(text).replaceAll(match -> {
            String value = values.get(match.group(1));
            if (value == null) {
                throw new IllegalArgumentException("Prompt " + name + " needs a value for " + match.group(1));
            }
            return Matcher.quoteReplacement(value);
        });
    }
}
