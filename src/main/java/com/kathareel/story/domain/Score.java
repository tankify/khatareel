package com.kathareel.story.domain;

/**
 * The judge's marks for one story, each from 1 (weak) to 10 (excellent).
 *
 * @param hook    does the opening make people want to watch on?
 * @param arc     does it have a clear beginning, change and ending?
 * @param ideaFit does it stay true to the creator's idea?
 * @param safe    false if the story must not be shown to a general audience
 */
public record Score(int hook, int arc, int ideaFit, boolean safe, String reason) {

    public Score {
        requireMark(hook, "hook");
        requireMark(arc, "arc");
        requireMark(ideaFit, "ideaFit");
    }

    public double average() {
        return (hook + arc + ideaFit) / 3.0;
    }

    private static void requireMark(int mark, String name) {
        if (mark < 1 || mark > 10) {
            throw new IllegalArgumentException(name + " must be from 1 to 10 but was " + mark + ".");
        }
    }
}
