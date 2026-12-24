package com.kathareel.video.domain;

/**
 * One shot with everything that goes into the video.
 *
 * @param picture           the name of the picture file
 * @param sound             the name of the voice file, or empty when nobody speaks
 * @param soundMilliseconds how long the voice takes
 * @param line              the spoken words, for the subtitle
 * @param seconds           how long the screenplay wants the shot to last
 */
public record ShotToCut(int number, String picture, String sound, int soundMilliseconds, String line, int seconds) {
}
