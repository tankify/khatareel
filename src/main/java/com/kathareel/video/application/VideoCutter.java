package com.kathareel.video.application;

import com.kathareel.video.domain.Clip;
import com.kathareel.video.domain.Clip.Kind;
import com.kathareel.video.domain.Clip.Movement;
import com.kathareel.video.domain.CutPlan;
import com.kathareel.video.domain.EpisodeToCut;
import com.kathareel.video.domain.ShotToCut;
import java.util.ArrayList;
import java.util.List;

/** Decides what is seen and heard at every moment. It uses no AI, so timing is always exact. */
public final class VideoCutter {

    /** A breath before the voice starts, so that people see who is speaking first. */
    public static final int VOICE_STARTS_AT_MILLISECONDS = 300;
    private static final int PAUSE_AFTER_VOICE_MILLISECONDS = 400;
    private static final int CARD_MILLISECONDS = 2_500;

    /** The voice was measured, so a shot can always wait until its line is finished. */
    public CutPlan plan(EpisodeToCut episode) {
        List<ShotToCut> shots = episode.shots();
        if (shots.isEmpty()) {
            throw new IllegalArgumentException("This episode has no shots yet.");
        }
        List<Clip> clips = new ArrayList<>();
        clips.add(card(Kind.TITLE, shots.get(0).picture(), "Episode " + episode.number() + "\n" + episode.title()));
        for (ShotToCut shot : shots) {
            Movement movement = Movement.values()[clips.size() % Movement.values().length];
            clips.add(new Clip(Kind.SHOT, shot.picture(), shot.sound(), shot.soundMilliseconds(), shot.line(),
                    frames(length(shot)), movement));
        }
        String ending = episode.last() ? "The End" : "To be continued";
        clips.add(card(Kind.ENDING, shots.get(shots.size() - 1).picture(), ending));
        return new CutPlan(clips);
    }

    private static int length(ShotToCut shot) {
        int planned = shot.seconds() * 1000;
        return shot.sound().isEmpty() ? planned : Math.max(planned,
                VOICE_STARTS_AT_MILLISECONDS + shot.soundMilliseconds() + PAUSE_AFTER_VOICE_MILLISECONDS);
    }

    private static Clip card(Kind kind, String picture, String text) {
        return new Clip(kind, picture, "", 0, text, frames(CARD_MILLISECONDS), Movement.CLOSER);
    }

    private static int frames(int milliseconds) {
        return (int) Math.ceil(milliseconds * CutPlan.FRAMES_PER_SECOND / 1000.0);
    }
}
