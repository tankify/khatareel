package com.kathareel.video.adapter;

import com.kathareel.tool.FileStore;
import com.kathareel.video.application.EpisodeCreator;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;

/** Offers finished videos to the web screen. Making one takes long, so that is a background job. */
public final class VideoApi implements WebFeature {

    private final EpisodeCreator creator;
    private final FileStore videos;

    public VideoApi(EpisodeCreator creator, FileStore videos) {
        this.creator = creator;
        this.videos = videos;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/video", "episodeId", creator::ofEpisode);
        server.getFile("/api/videos", "video/mp4", videos::locate);
    }
}
