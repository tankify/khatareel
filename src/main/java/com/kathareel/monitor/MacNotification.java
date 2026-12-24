package com.kathareel.monitor;

import com.kathareel.tool.CommandLineTool;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** Shows a notification in the corner of the screen. Does nothing on other computers. */
final class MacNotification implements AlertChannel {

    private static final Path PROGRAM = Path.of("/usr/bin/osascript");
    private static final Duration TIME_LIMIT = Duration.ofSeconds(10);

    @Override
    public void send(Alert alert) {
        if (!Files.isExecutable(PROGRAM)) {
            return;
        }
        // The words are arguments, not part of the script, so nothing in them can run.
        new CommandLineTool(PROGRAM, TIME_LIMIT).run(List.of(
                "-e", "on run argv",
                "-e", "display notification (item 2 of argv) with title \"KathaReel\" subtitle (item 1 of argv)",
                "-e", "end run",
                alert.subject(), alert.message()));
    }
}
