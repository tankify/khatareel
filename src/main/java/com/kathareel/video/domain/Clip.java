package com.kathareel.video.domain;

/**
 * One piece of the video: a picture that moves slowly, maybe with a voice and words on top.
 *
 * @param sound  the name of the voice file, or empty
 * @param text   the words on the picture, or empty
 * @param frames how long it lasts; whole frames, so picture and sound can never drift apart
 */
public record Clip(Kind kind, String picture, String sound, int soundMilliseconds, String text, int frames,
                   Movement movement) {

    /** Where the camera goes. Neighbouring clips differ, so the video does not feel mechanical. */
    public enum Movement {
        CLOSER,
        RIGHT,
        AWAY,
        LEFT
    }

    /** TITLE and ENDING show big words on a dark picture; SHOT shows subtitles. */
    public enum Kind {
        TITLE,
        SHOT,
        ENDING
    }
}
