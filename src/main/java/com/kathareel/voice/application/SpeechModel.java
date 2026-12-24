package com.kathareel.voice.application;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.voice.domain.Voice;

/** Any model that turns text into speech. */
@FunctionalInterface
public interface SpeechModel {

    /**
     * @return a WAV file with 16-bit samples
     * @throws ModelException if the line cannot be spoken
     */
    byte[] speak(String text, Voice voice);
}
