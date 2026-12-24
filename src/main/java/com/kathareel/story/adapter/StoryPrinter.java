package com.kathareel.story.adapter;

import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.StoryBatch;
import java.io.PrintStream;

/** Shows a batch in the terminal. */
public final class StoryPrinter {

    private final PrintStream out;

    public StoryPrinter(PrintStream out) {
        this.out = out;
    }

    public void print(StoryBatch batch) {
        int rank = 1;
        for (ScoredStory candidate : batch.stories()) {
            out.printf("%n#%d  %s  (%.1f / 10)%n", rank++, candidate.story().title(), candidate.score().average());
            out.println(candidate.story().logline());
            out.println();
            out.println(candidate.story().body());
            out.println();
            out.println("Judge: " + candidate.score().reason());
        }
    }
}
