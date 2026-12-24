package com.kathareel.story.application;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Story;
import java.util.List;
import java.util.Map;

/** Agent 1: turns one idea into several different stories. */
public final class StoryWriter {

    private static final PromptTemplate PROMPT = PromptTemplate.load("story-writer-v1");

    private final JsonModel model;

    public StoryWriter(JsonModel model) {
        this.model = model;
    }

    public List<Story> write(Idea idea, int storyCount) {
        Reply reply = model.ask(
                PROMPT.fill(Map.of("idea", idea.text(), "storyCount", String.valueOf(storyCount))),
                Reply.class);
        requireDifferentStories(reply.stories(), storyCount);
        return reply.stories().stream()
                .map(draft -> Story.writtenFor(idea, draft.title(), draft.logline(), draft.body()))
                .toList();
    }

    private static void requireDifferentStories(List<Draft> drafts, int expected) {
        int received = drafts == null ? 0 : drafts.size();
        if (received != expected) {
            throw new IllegalStateException(
                    "The story writer returned " + received + " stories instead of " + expected + ".");
        }
        long differentBodies = drafts.stream().map(Draft::body).distinct().count();
        if (differentBodies != expected) {
            throw new IllegalStateException("The story writer returned the same story twice.");
        }
    }

    /** What the model sends back. IDs are ours, so the model never supplies them. */
    record Reply(List<Draft> stories) {
    }

    record Draft(String title, String logline, String body) {
    }
}
