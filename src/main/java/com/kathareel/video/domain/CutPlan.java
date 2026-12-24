package com.kathareel.video.domain;

import java.util.List;

/** The whole video as a list of clips. The same plan always gives the same video. */
public record CutPlan(List<Clip> clips) {

    public static final int FRAMES_PER_SECOND = 30;

    public CutPlan {
        clips = List.copyOf(clips);
    }

    public int milliseconds() {
        return (int) (clips.stream().mapToLong(Clip::frames).sum() * 1000 / FRAMES_PER_SECOND);
    }
}
