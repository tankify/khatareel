package com.kathareel.frame.application;

import com.kathareel.frame.domain.Frame;
import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotToDraw;
import java.util.List;
import java.util.UUID;

/** Use cases for the pictures of an episode. Shots are drawn one by one, so work can stop and go on at any shot. */
public final class DrawFrames {

    private static final System.Logger LOG = System.getLogger(DrawFrames.class.getName());

    private final EpisodeShots episodeShots;
    private final FrameAgent agent;
    private final FrameRepository repository;

    public DrawFrames(EpisodeShots episodeShots, FrameAgent agent, FrameRepository repository) {
        this.episodeShots = episodeShots;
        this.agent = agent;
        this.repository = repository;
    }

    public FrameStatus draw(UUID episodeId, UUID shotId) {
        ShotToDraw shot = episodeShots.shotsOf(episodeId).stream()
                .filter(each -> each.id().equals(shotId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Shot " + shotId + " is not in this episode."));
        LOG.log(System.Logger.Level.INFO, "Drawing shot {0}", shot.number());
        Frame frame = agent.draw(shot, episodeShots.assetsFor(episodeId));
        repository.save(frame);
        return new FrameStatus(shotId, frame.picture(), true);
    }

    public List<FrameStatus> ofEpisode(UUID episodeId) {
        List<ShotToDraw> shots = episodeShots.shotsOf(episodeId);
        List<ShotAsset> assets = episodeShots.assetsFor(episodeId);
        List<Frame> frames = repository.findByShots(shots.stream().map(ShotToDraw::id).toList());
        return shots.stream()
                .flatMap(shot -> frames.stream()
                        .filter(frame -> frame.shotId().equals(shot.id()))
                        .map(frame -> new FrameStatus(shot.id(), frame.picture(),
                                agent.isCurrent(frame, shot, assets))))
                .toList();
    }

    /** @param current false when the shot or one of its assets changed after the picture was drawn */
    public record FrameStatus(UUID shotId, String picture, boolean current) {
    }
}
