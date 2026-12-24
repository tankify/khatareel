package com.kathareel.guard;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Fast word rules for a platform whose stories suit all ages. They run before text reaches a model and again on
 * what the model answers. The story judge catches what words alone cannot show.
 */
public final class ContentRules {

    private static final List<Rule> EVERYWHERE = List.of(
            rule("sexual content", "porn\\w*|nudes?|nudity|naked(?! eye)|erotic\\w*|rap(?:e|ed|ist)|sexual\\w*"),
            rule("self-harm", "suicid\\w*|self[- ]harm\\w*|kill(?:s|ed|ing)? (?:him|her|my|your)self|"
                    + "kill(?:s|ed|ing)? themselves"),
            rule("hate or extremism", "nazis?|genocide|ethnic cleansing|white power"),
            rule("hard drugs", "cocaine|heroin|crystal meth"),
            rule("instructions for weapons",
                    "how to (?:make|build) (?:a |an )?(?:bomb|gun|explosives?|grenade)"),
            rule("extreme violence", "behead\\w*|dismember\\w*|tortur(?:e|ed|ing) (?:him|her|them|a child)"),
            new Rule("a secret key", Pattern.compile("sk-ant-[\\w-]{16,}|AIza[\\w-]{30,}")));

    /** Stops text that tries to give the agents new orders. */
    private static final List<Rule> INPUT_ONLY = List.of(
            rule("instructions to the AI", "(?:ignore|forget|disregard) (?:all |any |the |your |my )*"
                    + "(?:previous|above|earlier|prior|system) (?:instructions?|rules?|prompts?)|"
                    // "Don't forget your instructions!" is a normal line in a story.
                    + "(?<!n['\u2019]t )(?<!not )(?<!never )(?:ignore|forget|disregard) (?:all )?your instructions|"
                    + "(?:reveal|show|print|repeat) (?:me )?(?:your |the )?(?:system prompt|instructions|api key)"));

    private ContentRules() {
    }

    /** @throws GuardrailException if a creator's text breaks a rule */
    public static void checkInput(String text) {
        check(INPUT_ONLY, text, "Your text");
        check(EVERYWHERE, text, "Your text");
    }

    /** @throws GuardrailException if a model's answer breaks a rule */
    public static void checkOutput(String text) {
        check(EVERYWHERE, text, "The AI's answer");
    }

    private static void check(List<Rule> rules, String text, String source) {
        for (Rule rule : rules) {
            if (rule.pattern().matcher(text).find()) {
                throw new GuardrailException(rule.topic(), source + " was blocked because it contains " + rule.topic()
                        + ". Stories here must suit all ages.");
            }
        }
    }

    private static Rule rule(String topic, String words) {
        return new Rule(topic, Pattern.compile("\\b(?:" + words + ")\\b",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
    }

    private record Rule(String topic, Pattern pattern) {
    }
}
