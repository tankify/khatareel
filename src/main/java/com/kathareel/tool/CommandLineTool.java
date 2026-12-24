package com.kathareel.tool;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** Runs a program that is installed on this computer. No shell reads the arguments, so any text is safe in them. */
public final class CommandLineTool {

    private static final int LOG_LINES_TO_SHOW = 4;

    private final Path program;
    private final Duration timeLimit;

    public CommandLineTool(Path program, Duration timeLimit) {
        this.program = program;
        this.timeLimit = timeLimit;
    }

    public static Optional<Path> find(List<Path> folders, String program) {
        return folders.stream()
                .map(folder -> folder.resolve(program))
                .filter(Files::isExecutable)
                .findFirst();
    }

    /**
     * Runs the program and waits for it.
     *
     * @return everything the program printed
     * @throws ToolException if it fails or takes too long
     */
    public String run(List<String> arguments) {
        List<String> command = new ArrayList<>(List.of(program.toString()));
        command.addAll(arguments);
        try {
            Path log = Files.createTempFile("kathareel-tool", ".log");
            try {
                return runWithLog(command, log);
            } finally {
                Files.deleteIfExists(log);
            }
        } catch (IOException e) {
            throw new ToolException(program.getFileName() + " could not run: " + e.getMessage(), false, e);
        }
    }

    private String runWithLog(List<String> command, Path log) throws IOException {
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        try {
            process.getOutputStream().close(); // the program must never wait for something to be typed
            if (!process.waitFor(timeLimit.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new ToolException(program.getFileName() + " took over " + timeLimit.toMinutes() + " minutes.",
                        true, null);
            }
            String output = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new ToolException(program.getFileName() + " failed. " + lastLines(output), false, null);
            }
            return output;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ToolException("Stopped while " + program.getFileName() + " was working.", false, e);
        } finally {
            process.descendants().forEach(ProcessHandle::destroy);
            process.destroy();
        }
    }

    private static String lastLines(String output) {
        List<String> lines = output.lines().filter(line -> !line.isBlank()).toList();
        return String.join(" | ", lines.subList(Math.max(0, lines.size() - LOG_LINES_TO_SHOW), lines.size()));
    }
}
