package com.kathareel.voice.adapter;

import com.kathareel.tool.FileCache;
import com.kathareel.voice.application.SpeechModel;
import com.kathareel.voice.domain.Voice;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Decorator: the same words in the same voice always sound the same, so they are spoken only once. */
final class CachingSpeechModel implements SpeechModel {

    private final SpeechModel model;
    private final FileCache cache;

    CachingSpeechModel(SpeechModel model, FileCache cache) {
        this.model = model;
        this.cache = cache;
    }

    @Override
    public byte[] speak(String text, Voice voice) {
        String key = String.join("\n", voice.model(), voice.language(), String.valueOf(voice.pitch()), text);
        try {
            return Files.readAllBytes(cache.get(key, file -> write(model.speak(text, voice), file)));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read a saved voice line", e);
        }
    }

    private static void write(byte[] wav, Path file) {
        try {
            Files.write(file, wav);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save a voice line", e);
        }
    }
}
