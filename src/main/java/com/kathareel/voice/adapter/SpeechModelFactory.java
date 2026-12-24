package com.kathareel.voice.adapter;

import com.kathareel.config.Settings;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.ProtectedCall;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.tool.FileCache;
import com.kathareel.voice.application.SpeechModel;
import java.nio.file.Path;

/** Builds the speech model chosen in the settings. */
public final class SpeechModelFactory {

    private static final String LOCAL = "local";

    private SpeechModelFactory() {
    }

    /** @param dataFolder where the downloaded model and spoken lines are kept */
    public static SpeechModel create(Settings settings, CircuitBreakers breakers, Path dataFolder) {
        String provider = providerIn(settings);
        return switch (provider) {
            case "sample" -> new SampleSpeechModel();
            case LOCAL -> {
                SpeechModel local = new LocalSpeechModel(settings.commandFolders(), dataFolder.resolve("models/voice"));
                ProtectedCall call = ProtectedCall.around("Voices on this Mac", breakers, Retry.never());
                yield new CachingSpeechModel((text, voice) -> call.run(() -> local.speak(text, voice)),
                        new FileCache(dataFolder.resolve("cache/voices"), "wav"));
            }
            default -> throw new IllegalArgumentException(
                    "KATHAREEL_VOICE_PROVIDER must be local or sample, but was " + provider + ".");
        };
    }

    /** Local is the default, because it is free and needs no key. */
    public static String providerIn(Settings settings) {
        return settings.find("KATHAREEL_VOICE_PROVIDER").orElse(LOCAL);
    }
}
