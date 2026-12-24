package com.kathareel.episode.domain;

/** How long the series is and which language the characters speak. */
public record SeriesFormat(int episodeCount, int secondsPerEpisode, String language) {

    private static final int EPISODES = 3;
    private static final int SECONDS = 60;

    public static SeriesFormat shortSeries(String language) {
        return new SeriesFormat(EPISODES, SECONDS, language);
    }
}
