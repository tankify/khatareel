package com.kathareel.video.application;

import com.kathareel.tool.FileCache;
import com.kathareel.tool.FileStore;
import com.kathareel.video.domain.CutPlan;
import com.kathareel.video.domain.EpisodeToCut;
import com.kathareel.video.domain.EpisodeVideo;
import java.util.Optional;
import java.util.UUID;

/** Agent and use case: finished pictures and voices in, one video per episode out. */
public final class EpisodeCreator {

    private static final System.Logger LOG = System.getLogger(EpisodeCreator.class.getName());

    private final EpisodesToCut episodes;
    private final VideoCutter cutter;
    private final VideoMaker maker;
    private final FileStore videos;
    private final VideoRepository repository;

    public EpisodeCreator(EpisodesToCut episodes, VideoCutter cutter, VideoMaker maker, FileStore videos,
                          VideoRepository repository) {
        this.episodes = episodes;
        this.cutter = cutter;
        this.maker = maker;
        this.videos = videos;
        this.repository = repository;
    }

    public VideoStatus make(UUID episodeId, VideoMaker.Progress progress) {
        EpisodeToCut episode = episodes.find(episodeId);
        if (!episode.missing().isEmpty()) {
            throw new IllegalArgumentException(episode.missing());
        }
        CutPlan plan = cutter.plan(episode);
        LOG.log(System.Logger.Level.INFO, "Making the video of episode {0} with {1} clips",
                episode.number(), plan.clips().size());
        String file = videos.adopt(maker.make(plan, progress));
        repository.save(new EpisodeVideo(episodeId, file, plan.milliseconds(), fingerprint(plan)));
        LOG.log(System.Logger.Level.INFO, "Saved a video of {0} seconds", plan.milliseconds() / 1000);
        return ofEpisode(episodeId);
    }

    public VideoStatus ofEpisode(UUID episodeId) {
        EpisodeToCut episode = episodes.find(episodeId);
        Optional<EpisodeVideo> video = repository.findByEpisode(episodeId);
        boolean current = video.isPresent() && episode.missing().isEmpty()
                && video.get().fingerprint().equals(fingerprint(cutter.plan(episode)));
        return new VideoStatus(video.map(EpisodeVideo::file).orElse(""),
                video.map(EpisodeVideo::milliseconds).orElse(0), current, episode.missing());
    }

    /** Records print all their fields, so any change in the plan changes this code. */
    private static String fingerprint(CutPlan plan) {
        return FileCache.hash(plan.toString());
    }

    /**
     * @param file    the name of the video, or empty while there is none
     * @param current false when something in the episode changed after the video was made
     * @param missing what must be finished before a new video can be made, or empty
     */
    public record VideoStatus(String file, int milliseconds, boolean current, String missing) {
    }
}
