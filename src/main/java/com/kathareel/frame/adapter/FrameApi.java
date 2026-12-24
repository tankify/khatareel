package com.kathareel.frame.adapter;

import com.kathareel.frame.application.DrawFrames;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.UUID;

/** Offers the pictures of shots to the web screen. */
public final class FrameApi implements WebFeature {

    private final DrawFrames drawFrames;

    public FrameApi(DrawFrames drawFrames) {
        this.drawFrames = drawFrames;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/frames", "episodeId", drawFrames::ofEpisode);
        server.post("/api/frames/draw", DrawRequest.class, this::draw);
    }

    private DrawFrames.FrameStatus draw(DrawRequest request) {
        if (request.episodeId() == null || request.shotId() == null) {
            throw new IllegalArgumentException("The request needs an episodeId and a shotId.");
        }
        return drawFrames.draw(request.episodeId(), request.shotId());
    }

    record DrawRequest(UUID episodeId, UUID shotId) {
    }
}
