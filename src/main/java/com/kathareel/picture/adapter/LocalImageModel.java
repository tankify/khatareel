package com.kathareel.picture.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.picture.application.ImageModel;
import com.kathareel.picture.application.ImagePrompt;
import com.kathareel.tool.CommandLineTool;
import com.kathareel.tool.ToolException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Draws on this Mac with the free FLUX.2 klein model, through the mflux command line tool.
 * See https://github.com/filipstrand/mflux
 */
final class LocalImageModel implements ImageModel {

    static final String DRAW_COMMAND = "mflux-generate-flux2";
    static final String DRAW_WITH_REFERENCES_COMMAND = "mflux-generate-flux2-edit";

    private static final Duration TIME_LIMIT = Duration.ofMinutes(15);

    private final List<Path> commandFolders;
    /** One picture at a time: two would not fit in memory. */
    private final ReentrantLock oneAtATime = new ReentrantLock();

    LocalImageModel(List<Path> commandFolders) {
        this.commandFolders = List.copyOf(commandFolders);
    }

    @Override
    public byte[] draw(ImagePrompt prompt) {
        waitForTurn();
        try {
            return drawInTemporaryFolder(prompt);
        } catch (IOException e) {
            throw new ModelException("The image tool could not run: " + e.getMessage(), false, e);
        } finally {
            oneAtATime.unlock();
        }
    }

    /** Lets go when the app stops, so that a waiting job does not start a new picture then. */
    private void waitForTurn() {
        try {
            oneAtATime.lockInterruptibly();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ModelException("Stopped while waiting to draw.", false, e);
        }
    }

    private byte[] drawInTemporaryFolder(ImagePrompt prompt) throws IOException {
        Path folder = Files.createTempDirectory("kathareel-picture");
        Path picture = folder.resolve("picture.png");
        try {
            tool(prompt).run(arguments(prompt, picture));
            if (!Files.exists(picture)) {
                throw new ModelException("The image tool made no picture.", false);
            }
            return Files.readAllBytes(picture);
        } catch (ToolException e) {
            throw new ModelException("The picture could not be drawn. " + e.getMessage(), e.retryable(), e);
        } finally {
            Files.deleteIfExists(picture);
            Files.deleteIfExists(folder);
        }
    }

    private CommandLineTool tool(ImagePrompt prompt) {
        String command = prompt.references().isEmpty() ? DRAW_COMMAND : DRAW_WITH_REFERENCES_COMMAND;
        Path program = CommandLineTool.find(commandFolders, command)
                .orElseThrow(() -> new ModelException("The image tool is not installed. See 'Real pictures' in "
                        + "README.md, or set KATHAREEL_IMAGE_PROVIDER=sample in .env.", false));
        return new CommandLineTool(program, TIME_LIMIT);
    }

    private static List<String> arguments(ImagePrompt prompt, Path picture) {
        List<String> arguments = new ArrayList<>(
                List.of("--model", "flux2-klein-4b", "--quantize", "8", "--steps", "4"));
        if (!prompt.references().isEmpty()) {
            arguments.add("--image-paths");
            prompt.references().forEach(reference -> arguments.add(reference.toString()));
        }
        arguments.addAll(List.of(
                "--width", String.valueOf(prompt.shape().width()),
                "--height", String.valueOf(prompt.shape().height()),
                "--seed", String.valueOf(prompt.seed()),
                "--output", picture.toString(),
                "--prompt", prompt.text()));
        return arguments;
    }
}
