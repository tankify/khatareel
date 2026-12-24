package com.kathareel.video.application;

import com.kathareel.video.domain.CutPlan;
import java.nio.file.Path;

/** Turns a plan into a video file. An AI video model could make the clips behind this same interface. */
public interface VideoMaker {

    /**
     * Makes an MP4 and checks it.
     *
     * @param progress told after each finished clip
     * @return a temporary file, which the caller moves or deletes
     */
    Path make(CutPlan plan, Progress progress);

    /** Tells how many of all clips are ready. */
    @FunctionalInterface
    interface Progress {
        void clipReady(int ready, int all);
    }
}
