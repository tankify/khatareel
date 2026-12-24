package com.kathareel.production.application;

/** The parts of the work that can run on their own, for one episode or for all of them. */
public enum Step {
    SCREENPLAYS("Screenplays"),
    /** Replaces screenplays that are already there. */
    SCREENPLAYS_AGAIN("New screenplays"),
    LOOKS("Characters, places and props"),
    PICTURES("Pictures"),
    VOICES("Voices"),
    /** Draws and records what is missing, then makes the video. */
    VIDEOS("Videos");

    private final String title;

    Step(String title) {
        this.title = title;
    }

    /** The name on the screen. */
    public String title() {
        return title;
    }

    public boolean needsScreenplay() {
        return this == PICTURES || this == VOICES || this == VIDEOS;
    }

    public String kindForAll() {
        return "ALL_" + name();
    }

    public String kindForEpisode() {
        return "EPISODE_" + name();
    }
}
