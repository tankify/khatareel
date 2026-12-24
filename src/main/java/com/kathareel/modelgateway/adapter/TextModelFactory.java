package com.kathareel.modelgateway.adapter;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;

/** Builds the model chosen in the settings. A new provider means one new class and one new line here. */
public final class TextModelFactory {

    private static final int MAX_ATTEMPTS = 3;
    private static final Duration FIRST_WAIT = Duration.ofSeconds(2);

    private TextModelFactory() {
    }

    public static TextModel create(Settings settings) {
        String provider = settings.require("KATHAREEL_PROVIDER");
        return switch (provider) {
            case "sample" -> new SampleTextModel();
            case "anthropic" -> withRetries(new AnthropicTextModel(
                    AnthropicTextModel.DEFAULT_BASE,
                    settings.require("ANTHROPIC_API_KEY"),
                    settings.find("KATHAREEL_MODEL").orElse(AnthropicTextModel.DEFAULT_MODEL)));
            case "gemini" -> withRetries(new GeminiTextModel(
                    GeminiTextModel.DEFAULT_BASE,
                    settings.require("GEMINI_API_KEY"),
                    settings.find("KATHAREEL_MODEL").orElse(GeminiTextModel.DEFAULT_MODEL)));
            default -> throw new IllegalArgumentException(
                    "KATHAREEL_PROVIDER must be sample, anthropic or gemini, but was " + provider + ".");
        };
    }

    private static TextModel withRetries(TextModel model) {
        return new RetryingTextModel(model, MAX_ATTEMPTS, FIRST_WAIT);
    }
}
