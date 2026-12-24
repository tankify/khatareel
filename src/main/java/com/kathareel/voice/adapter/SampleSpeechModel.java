package com.kathareel.voice.adapter;

import com.kathareel.voice.application.SpeechModel;
import com.kathareel.voice.domain.Voice;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/** Hums a quiet tone for as long as the line would take, so the whole flow can be tried without a speech model. */
final class SampleSpeechModel implements SpeechModel {

    private static final int RATE = 24_000;
    private static final double SECONDS_PER_WORD = 0.35;
    private static final double LOUDNESS = 3_000;

    @Override
    public byte[] speak(String text, Voice voice) {
        int samples = (int) (text.strip().split("\\s+").length * SECONDS_PER_WORD * RATE);
        double tone = 220 * voice.pitch();
        byte[] sound = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            int value = (int) (LOUDNESS * Math.sin(2 * Math.PI * tone * i / RATE));
            sound[2 * i] = (byte) value;
            sound[2 * i + 1] = (byte) (value >> 8);
        }
        AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        try (AudioInputStream input = new AudioInputStream(new ByteArrayInputStream(sound), format, samples)) {
            AudioSystem.write(input, AudioFileFormat.Type.WAVE, wav);
            return wav.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not make the sample sound", e);
        }
    }
}
