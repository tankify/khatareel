package com.kathareel.video.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.tool.CommandLineTool;
import com.kathareel.tool.ToolException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Finds FFmpeg: the one that is installed, or else one that the tool "uv" downloads, about 21 MB. So nobody has to
 * install it by hand.
 */
final class FfmpegFinder implements Supplier<Path> {

    private static final Duration TIME_LIMIT = Duration.ofMinutes(5);
    private static final String DOWNLOAD = "imageio-ffmpeg==0.7.0";

    private final List<Path> commandFolders;
    private Path found;

    FfmpegFinder(List<Path> commandFolders) {
        this.commandFolders = List.copyOf(commandFolders);
    }

    @Override
    public synchronized Path get() {
        if (found == null || !Files.isExecutable(found)) {
            found = CommandLineTool.find(commandFolders, "ffmpeg").orElseGet(this::download);
        }
        return found;
    }

    private Path download() {
        Path uv = CommandLineTool.find(commandFolders, "uv").orElseThrow(() -> new ModelException(
                "FFmpeg, which makes the video, is not installed. See 'Voices and video' in README.md.", false));
        try {
            String output = new CommandLineTool(uv, TIME_LIMIT).run(List.of("run", "--quiet", "--no-project",
                    "--with", DOWNLOAD, "python", "-c",
                    "import imageio_ffmpeg; print('ffmpeg at ' + imageio_ffmpeg.get_ffmpeg_exe())"));
            return output.lines()
                    .filter(line -> line.startsWith("ffmpeg at "))
                    .map(line -> Path.of(line.substring("ffmpeg at ".length()).strip()))
                    .filter(Files::isExecutable)
                    .findFirst()
                    .orElseThrow(() -> new ModelException("The downloaded FFmpeg was not found.", false));
        } catch (ToolException e) {
            throw new ModelException("FFmpeg could not be downloaded. " + e.getMessage(), true, e);
        }
    }
}
