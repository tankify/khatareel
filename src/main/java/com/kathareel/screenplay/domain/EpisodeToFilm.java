package com.kathareel.screenplay.domain;

import java.util.UUID;

/**
 * One episode, as this feature sees it.
 *
 * @param ending        the cliffhanger, or empty for the last episode
 * @param seriesOutline all episodes in short, so that names and events stay the same across the series
 */
public record EpisodeToFilm(UUID id, int number, String title, String summary, String ending, String seriesOutline) {
}
