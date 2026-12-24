package com.kathareel.modelgateway.adapter;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.adapter.FallbackTextModel.Candidate;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.ProtectedCall;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.modelgateway.application.TextModel;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

/** Builds the model chosen in the settings. A new provider means one new class and one new line here. */
public final class TextModelFactory {

    private static final int MAX_ATTEMPTS = 2;
    private static final Duration FIRST_WAIT = Duration.ofSeconds(2);
    /** One failure is enough to rest a Gemini model, because another free one can answer at once. */
    private static final int FAILURES_BEFORE_REST = 1;
    private static final Duration BUSY_MODEL_REST = Duration.ofMinutes(5);

    private TextModelFactory() {
    }

    public static TextModel create(Settings settings, CircuitBreakers breakers) {
        String provider = settings.require("KATHAREEL_PROVIDER");
        return switch (provider) {
            case "sample" -> new SampleTextModel();
            case "anthropic" -> anthropic(settings, breakers);
            case "gemini" -> geminiWithFallback(settings, breakers);
            default -> throw new IllegalArgumentException(
                    "KATHAREEL_PROVIDER must be sample, anthropic or gemini, but was " + provider + ".");
        };
    }

    private static TextModel anthropic(Settings settings, CircuitBreakers breakers) {
        String model = settings.find("KATHAREEL_MODEL").orElse(AnthropicTextModel.DEFAULT_MODEL);
        TextModel claude = new AnthropicTextModel(
                AnthropicTextModel.DEFAULT_BASE, settings.require("ANTHROPIC_API_KEY"), model);
        ProtectedCall call = ProtectedCall.around(model, breakers, retry());
        return prompt -> call.run(() -> claude.complete(prompt));
    }

    /** Tries the model from the settings first, then the other free ones. Retries only when all are busy. */
    private static TextModel geminiWithFallback(Settings settings, CircuitBreakers breakers) {
        String apiKey = settings.require("GEMINI_API_KEY");
        List<Candidate> candidates = Stream.concat(
                        settings.find("KATHAREEL_MODEL").stream(),
                        GeminiTextModel.FREE_MODELS.stream())
                .distinct()
                .map(name -> new Candidate(
                        new GeminiTextModel(GeminiTextModel.DEFAULT_BASE, apiKey, name),
                        breakers.create(name, FAILURES_BEFORE_REST, BUSY_MODEL_REST)))
                .toList();
        TextModel gemini = new FallbackTextModel(candidates);
        return prompt -> retry().call(prompt.name(), () -> gemini.complete(prompt));
    }

    private static Retry retry() {
        return new Retry(MAX_ATTEMPTS, FIRST_WAIT);
    }
}
