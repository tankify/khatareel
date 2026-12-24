package com.kathareel.video.adapter;

import com.kathareel.config.Settings;
import com.kathareel.tool.FileCache;
import com.kathareel.tool.FileStore;
import com.kathareel.video.application.VideoMaker;

/** Builds the tool that makes videos. */
public final class VideoMakerFactory {

    private VideoMakerFactory() {
    }

    /** @param clips keeps finished clips, so that they are not made twice */
    public static VideoMaker create(Settings settings, FileStore pictures, FileStore sounds, FileCache clips) {
        return new FfmpegVideoMaker(new FfmpegFinder(settings.commandFolders()), pictures, sounds, clips);
    }
}
