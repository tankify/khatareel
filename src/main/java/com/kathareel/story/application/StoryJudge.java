package com.kathareel.story.application;

import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.Score;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Agent that scores stories. It is separate from the writer so that no agent marks its own work. */
public final class StoryJudge {

    private static final PromptTemplate PROMPT = PromptTemplate.load("story-judge-v1");

    private final JsonModel model;

    public StoryJudge(JsonModel model) {
        this.model = model;
    }

    public List<ScoredStory> score(Idea idea, List<Story> stories) {
        Reply reply = model.ask(
                PROMPT.fill(Map.of("idea", idea.text(), "stories", numbered(stories))),
                Reply.class);
        if (reply.scores() == null || reply.scores().size() != stories.size()) {
            throw new IllegalStateException("The story judge must return exactly one score per story.");
        }
        List<ScoredStory> scored = new ArrayList<>();
        for (int i = 0; i < stories.size(); i++) {
            scored.add(new ScoredStory(stories.get(i), reply.scores().get(i)));
        }
        return scored;
    }

    private static String numbered(List<Story> stories) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < stories.size(); i++) {
            Story story = stories.get(i);
            text.append("Story ").append(i + 1).append(": ").append(story.title()).append('\n')
                    .append(story.logline()).append('\n')
                    .append(story.body()).append("\n\n");
        }
        return text.toString();
    }

    record Reply(List<Score> scores) {
    }
}
