package com.kathareel.voice.domain;

import java.util.UUID;

/**
 * The sound of one line, with what it was made from.
 *
 * @param audio the name of the sound file
 */
public record Recording(UUID shotId, String audio, int milliseconds, String text, String voiceId) {

    /** False when the words or the character's voice changed after this was recorded. */
    public boolean matches(SpokenLine line, String currentVoiceId) {
        return text.equals(line.text()) && voiceId.equals(currentVoiceId);
    }
}
