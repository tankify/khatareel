package com.kathareel.frame.application;

import com.kathareel.frame.domain.Frame;
import com.kathareel.frame.domain.FramePlan;
import com.kathareel.frame.domain.ShotAsset;
import com.kathareel.frame.domain.ShotToDraw;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.picture.application.ImagePrompt;
import com.kathareel.tool.FileStore;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Agent that draws one shot from the locked pictures of its characters, place and props. */
public final class FrameAgent {

    private final FramePlanner planner;
    private final ImageModel imageModel;
    private final FileStore pictures;

    public FrameAgent(FramePlanner planner, ImageModel imageModel, FileStore pictures) {
        this.planner = planner;
        this.imageModel = imageModel;
        this.pictures = pictures;
    }

    public Frame draw(ShotToDraw shot, List<ShotAsset> assets) {
        FramePlan plan = planner.plan(shot, assets);
        List<Path> references = plan.references().stream()
                .map(asset -> pictures.locate(asset.picture()))
                .toList();
        long seed = ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE);
        byte[] png = imageModel.draw(new ImagePrompt(plan.prompt(), references, ImagePrompt.Shape.WIDE, seed));
        return new Frame(shot.id(), pictures.save(png), plan.prompt(), seed, plan.assetVersionIds());
    }

    /** Is this picture still right for the shot as it is now? */
    public boolean isCurrent(Frame frame, ShotToDraw shot, List<ShotAsset> assets) {
        try {
            return frame.matches(planner.plan(shot, assets));
        } catch (IllegalArgumentException e) {
            return false; // the shot cannot be drawn now, for example because a look is open for changes
        }
    }
}
