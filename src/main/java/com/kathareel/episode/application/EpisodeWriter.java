package com.kathareel.episode.application;

import com.kathareel.episode.domain.CopyCheck;
import com.kathareel.episode.domain.Episode;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.PickedStory;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.PromptTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Agent that expands one picked story into the outline of a series. */
public final class EpisodeWriter {

    private static final PromptTemplate PROMPT = PromptTemplate.load("episode-writer-v2");
    /** Names and places repeat naturally. Above this share, the model is copying instead of inventing. */
    private static final double MAX_COPIED_SHARE = 0.30;

    private final JsonModel model;
    private final SeriesFormat format;

    public EpisodeWriter(JsonModel model, SeriesFormat format) {
        this.model = model;
        this.format = format;
    }

    public EpisodePlan write(PickedStory story) {
        Prompt prompt = PROMPT.fill(Map.of(
                "episodeCount", String.valueOf(format.episodeCount()),
                "seconds", String.valueOf(format.secondsPerEpisode()),
                "language", format.language(),
                "title", story.title(),
                "logline", story.logline(),
                "body", story.body()));
        return model.askWithRules(prompt, Reply.class, reply -> toPlan(story, reply));
    }

    private EpisodePlan toPlan(PickedStory story, Reply reply) {
        int received = reply.episodes() == null ? 0 : reply.episodes().size();
        if (received != format.episodeCount()) {
            throw new IllegalArgumentException(
                    "Expected " + format.episodeCount() + " episodes but received " + received + ".");
        }
        CopyCheck copyCheck = new CopyCheck(story.body());
        List<Episode> episodes = new ArrayList<>();
        for (Draft draft : reply.episodes()) {
            int number = episodes.size() + 1;
            String cliffhanger = number == received ? "" : draft.cliffhanger();
            Episode episode = Episode.create(number, draft.title(), draft.summary(), cliffhanger);
            requireOriginal(episode, copyCheck);
            episodes.add(episode);
        }
        return new EpisodePlan(story.id(), episodes);
    }

    private static void requireOriginal(Episode episode, CopyCheck copyCheck) {
        double copied = copyCheck.copiedShare(episode.summary());
        if (copied > MAX_COPIED_SHARE) {
            throw new IllegalArgumentException("Episode " + episode.number() + " copies "
                    + Math.round(copied * 100) + "% of its phrases from the story. Invent new events for it.");
        }
    }

    /** What the model sends back. We number the episodes and give them IDs ourselves. */
    record Reply(List<Draft> episodes) {
    }

    record Draft(String title, String summary, String cliffhanger) {
    }
}
