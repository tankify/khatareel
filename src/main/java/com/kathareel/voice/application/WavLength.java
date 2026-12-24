package com.kathareel.voice.application;

import com.kathareel.modelgateway.application.ModelException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/** Measures sound. The video is cut to these times, so they are read from the file and never guessed. */
final class WavLength {

    private WavLength() {
    }

    static int milliseconds(byte[] wav) {
        try (AudioInputStream sound = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))) {
            AudioFormat format = sound.getFormat();
            int milliseconds = (int) Math.round(sound.getFrameLength() * 1000.0 / format.getFrameRate());
            if (milliseconds <= 0) {
                throw new ModelException("The speech model sent an empty sound.", false);
            }
            return milliseconds;
        } catch (UnsupportedAudioFileException | IOException e) {
            throw new ModelException("The speech model sent a sound that cannot be read.", false, e);
        }
    }
}
