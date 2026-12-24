package com.kathareel.video.adapter;

import com.kathareel.config.Trace;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.tool.CommandLineTool;
import com.kathareel.tool.FileCache;
import com.kathareel.tool.FileStore;
import com.kathareel.tool.ToolException;
import com.kathareel.video.application.VideoCutter;
import com.kathareel.video.application.VideoMaker;
import com.kathareel.video.domain.Clip;
import com.kathareel.video.domain.CutPlan;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Makes the video with FFmpeg. Each clip is a file of its own, a few at a time, and is kept in a cache: after a change
 * in one shot, only that clip is made again. Then the clips are joined and the finished file is checked.
 */
final class FfmpegVideoMaker implements VideoMaker {

    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int SOUND_RATE = 48_000;
    private static final int SAMPLES_PER_FRAME = SOUND_RATE / CutPlan.FRAMES_PER_SECOND;
    /** Moving inside a bigger picture hides the small jumps of whole pixels. */
    private static final int SMOOTHNESS = 3;
    private static final double ZOOM = 0.08;
    private static final double FADE_SECONDS = 0.5;
    private static final int MAX_CLIPS_AT_ONCE = 4;
    private static final Duration TIME_LIMIT = Duration.ofMinutes(10);
    private static final int ALLOWED_DIFFERENCE_MILLISECONDS = 300;
    private static final Pattern LENGTH = Pattern.compile("Duration: (\\d+):(\\d+):(\\d+)\\.(\\d+)");
    /** Raise this when clips are made in a new way, so that old ones in the cache are not used. */
    private static final String RECIPE = "recipe 1";

    private final Supplier<Path> ffmpeg;
    private final FileStore pictures;
    private final FileStore sounds;
    private final FileCache clips;
    private final WordCard wordCard = new WordCard(WIDTH, HEIGHT);

    /** @param ffmpeg finds the program; asked only when a video is made */
    FfmpegVideoMaker(Supplier<Path> ffmpeg, FileStore pictures, FileStore sounds, FileCache clips) {
        this.ffmpeg = ffmpeg;
        this.pictures = pictures;
        this.sounds = sounds;
        this.clips = clips;
    }

    @Override
    public Path make(CutPlan plan, Progress progress) {
        try {
            CommandLineTool tool = new CommandLineTool(ffmpeg.get(), TIME_LIMIT);
            Path video = join(tool, makeClips(tool, plan.clips(), progress));
            check(tool, video, plan.milliseconds());
            return video;
        } catch (ToolException e) {
            throw new ModelException("The video could not be made. " + e.getMessage(), e.retryable(), e);
        } catch (IOException e) {
            throw new ModelException("The video could not be made: " + e.getMessage(), false, e);
        }
    }

    private List<Path> makeClips(CommandLineTool tool, List<Clip> plan, Progress progress) {
        AtomicInteger ready = new AtomicInteger();
        int atOnce = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, MAX_CLIPS_AT_ONCE);
        try (ExecutorService threads = Executors.newFixedThreadPool(atOnce)) {
            List<CompletableFuture<Path>> work = plan.stream()
                    .map(clip -> CompletableFuture.supplyAsync(Trace.carry(() -> makeClip(tool, clip)), threads))
                    .toList();
            try {
                List<Path> files = new ArrayList<>();
                for (CompletableFuture<Path> each : work) {
                    files.add(each.join());
                    progress.clipReady(ready.incrementAndGet(), plan.size());
                }
                return files;
            } catch (CompletionException e) {
                threads.shutdownNow();
                throw e.getCause() instanceof RuntimeException cause ? cause : e;
            } catch (RuntimeException e) {
                threads.shutdownNow(); // the job was cancelled
                throw e;
            }
        }
    }

    private Path makeClip(CommandLineTool tool, Clip clip) {
        return clips.get(RECIPE + clip, file -> {
            try {
                Path words = Files.createTempFile("kathareel-words", ".png");
                try {
                    wordCard.draw(clip, words);
                    Trace.span("Make a video clip", () -> tool.run(clipArguments(clip, words, file)));
                } finally {
                    Files.deleteIfExists(words);
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Could not write the words of a clip", e);
            }
        });
    }

    private List<String> clipArguments(Clip clip, Path words, Path file) {
        double seconds = (double) clip.frames() / CutPlan.FRAMES_PER_SECOND;
        boolean speaks = !clip.sound().isEmpty();
        String fade = switch (clip.kind()) {
            case TITLE -> number(",fade=t=in:st=0:d=%.3f", FADE_SECONDS);
            case ENDING -> number(",fade=t=out:st=%.3f:d=%.3f", seconds - FADE_SECONDS, FADE_SECONDS);
            case SHOT -> "";
        };
        String picture = "[0:v]scale=%d:%d:flags=lanczos,%s:d=%d:s=%dx%d:fps=%d,setsar=1[moving];".formatted(
                WIDTH * SMOOTHNESS, HEIGHT * SMOOTHNESS, movement(clip), clip.frames(), WIDTH, HEIGHT,
                CutPlan.FRAMES_PER_SECOND);
        String overlay = "[moving][1:v]overlay=0:0:eof_action=repeat" + fade + ",format=yuv420p[picture];";
        String voice = speaks
                ? "[2:a]aresample=%d,aformat=sample_fmts=s16:channel_layouts=stereo,adelay=%d:all=1,apad,".formatted(
                        SOUND_RATE, VideoCutter.VOICE_STARTS_AT_MILLISECONDS)
                : "[2:a]";
        String sound = voice + "atrim=end_sample=" + (long) clip.frames() * SAMPLES_PER_FRAME + "[sound]";

        List<String> arguments = new ArrayList<>(List.of("-hide_banner", "-v", "error", "-y",
                "-i", pictures.locate(clip.picture()).toString(), "-i", words.toString()));
        arguments.addAll(speaks
                ? List.of("-i", sounds.locate(clip.sound()).toString())
                : List.of("-f", "lavfi", "-i", "anullsrc=r=" + SOUND_RATE + ":cl=stereo"));
        arguments.addAll(List.of("-filter_complex", picture + overlay + sound,
                "-map", "[picture]", "-map", "[sound]", "-frames:v", String.valueOf(clip.frames()),
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "18", "-c:a", "pcm_s16le", file.toString()));
        return arguments;
    }

    /** Slow camera moves. "on" is the number of the frame, counted by FFmpeg. */
    private static String movement(Clip clip) {
        String done = "on/" + Math.max(1, clip.frames() - 1);
        String middleX = "(iw-iw/zoom)/2";
        String zoom = number("%.3f", 1 + ZOOM);
        String zoomExpression = switch (clip.movement()) {
            case CLOSER -> number("1+%.3f*", ZOOM) + done;
            case AWAY -> zoom + number("-%.3f*", ZOOM) + done;
            case LEFT, RIGHT -> zoom;
        };
        String x = switch (clip.movement()) {
            case CLOSER, AWAY -> middleX;
            case RIGHT -> "(iw-iw/zoom)*" + done;
            case LEFT -> "(iw-iw/zoom)*(1-" + done + ")";
        };
        return "zoompan=z='" + zoomExpression + "':x='" + x + "':y='(ih-ih/zoom)/2'";
    }

    /** Copies the pictures as they are and evens out the loudness of the whole episode. */
    private static Path join(CommandLineTool tool, List<Path> files) throws IOException {
        Path list = Files.createTempFile(files.get(0).getParent(), "list", ".txt");
        Path video = Files.createTempFile("kathareel-video", ".mp4");
        try {
            Files.writeString(list, files.stream()
                    .map(file -> "file " + file.getFileName()) // next to the list, so the folder name does not matter
                    .collect(Collectors.joining("\n")));
            Trace.span("Join the video", () -> tool.run(List.of("-hide_banner", "-v", "error", "-y",
                    "-f", "concat", "-i", list.toString(),
                    "-c:v", "copy", "-af", "loudnorm=I=-16:TP=-1.5:LRA=11,aresample=" + SOUND_RATE,
                    "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", video.toString())));
            return video;
        } catch (RuntimeException e) {
            Files.deleteIfExists(video);
            throw e;
        } finally {
            Files.deleteIfExists(list);
        }
    }

    /** Plays the whole file once without showing it. A broken or too short video never reaches the creator. */
    private static void check(CommandLineTool tool, Path video, int expectedMilliseconds) throws IOException {
        try {
            String report = tool.run(List.of("-hide_banner", "-nostats", "-xerror",
                    "-i", video.toString(), "-f", "null", "-"));
            Matcher length = LENGTH.matcher(report);
            boolean complete = length.find()
                    && Math.abs(milliseconds(length) - expectedMilliseconds) <= ALLOWED_DIFFERENCE_MILLISECONDS
                    && report.contains("Video: h264") && report.contains("Audio: aac");
            if (!complete) {
                throw new ModelException("The finished video did not pass its check, so it was not saved.", false);
            }
        } catch (RuntimeException e) {
            Files.deleteIfExists(video);
            throw e;
        }
    }

    private static int milliseconds(Matcher length) {
        int seconds = Integer.parseInt(length.group(1)) * 3600 + Integer.parseInt(length.group(2)) * 60
                + Integer.parseInt(length.group(3));
        return seconds * 1000 + Integer.parseInt((length.group(4) + "00").substring(0, 3));
    }

    /** FFmpeg needs a dot in numbers, whatever this computer's language is. */
    private static String number(String format, Object... values) {
        return String.format(Locale.ROOT, format, values);
    }
}
