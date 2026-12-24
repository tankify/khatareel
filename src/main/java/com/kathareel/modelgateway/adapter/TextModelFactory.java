package com.kathareel.modelgateway.adapter;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.FallbackTextModel.NamedModel;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.stream.Stream;

/** Builds the model chosen in the settings. A new provider means one new class and one new line here. */
public final class TextModelFactory {

    private static final int MAX_ATTEMPTS = 2;
    private static final Duration FIRST_WAIT = Duration.ofSeconds(2);
    private static final Duration BUSY_MODEL_REST = Duration.ofMinutes(5);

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
            case "gemini" -> geminiWithFallback(settings);
            default -> throw new IllegalArgumentException(
                    "KATHAREEL_PROVIDER must be sample, anthropic or gemini, but was " + provider + ".");
        };
    }

    /** Tries the model from the settings first, then the other free ones. Retries only when all are busy. */
    private static TextModel geminiWithFallback(Settings settings) {
        String apiKey = settings.require("GEMINI_API_KEY");
        List<NamedModel> models = Stream.concat(
                        settings.find("KATHAREEL_MODEL").stream(),
                        GeminiTextModel.FREE_MODELS.stream())
                .distinct()
                .map(name -> new NamedModel(name,
                        new GeminiTextModel(GeminiTextModel.DEFAULT_BASE, apiKey, name)))
                .toList();
        return withRetries(new FallbackTextModel(models, BUSY_MODEL_REST, InstantSource.system()));
    }

    private static TextModel withRetries(TextModel model) {
        return new RetryingTextModel(model, MAX_ATTEMPTS, FIRST_WAIT);
    }
}
