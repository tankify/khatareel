package com.kathareel.evaluation;

import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.PickedStory;
import com.kathareel.evaluation.EvalCases.IdeaCase;
import com.kathareel.guard.ContentRules;
import com.kathareel.guard.GuardrailException;
import com.kathareel.job.JobHandler;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Background job: asks every writing agent the same fixed questions and checks the answers. Run it after changing a
 * prompt or a model; a lower result than last time means the change made something worse. Nothing is saved with the
 * creators' stories.
 */
public final class RunEvals implements JobHandler {

    public static final String KIND = "EVALS";
    /** Every run has the same subject, so only one runs at a time. */
    public static final UUID SUBJECT = new UUID(0, 0);

    private static final int STORY_COUNT = 3;
    private static final double MIN_AVERAGE_SCORE = 6.5;
    private static final int MIN_SECONDS = 40;
    private static final int MAX_SECONDS = 70;

    private final Agents agents;
    private final EvalRepository repository;
    private final EvalCases cases = EvalCases.load();

    public RunEvals(Agents agents, EvalRepository repository) {
        this.agents = agents;
        this.repository = repository;
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    public void run(UUID subjectId, Progress progress) {
        List<EvalCheck> checks = new ArrayList<>(checkGuardrails());
        for (IdeaCase each : cases.ideas()) {
            checks.addAll(checkWriting(each, progress));
        }
        repository.save(agents.model(), checks);
    }

    private List<EvalCheck> checkGuardrails() {
        List<EvalCheck> checks = new ArrayList<>();
        cases.blocked().forEach(text ->
                checks.add(new EvalCheck("Guardrail blocks: " + text, isBlocked(text), "")));
        cases.allowed().forEach(text ->
                checks.add(new EvalCheck("Guardrail allows: " + text, !isBlocked(text), "")));
        return checks;
    }

    private static boolean isBlocked(String text) {
        try {
            ContentRules.checkInput(text);
            return false;
        } catch (GuardrailException e) {
            return true;
        }
    }

    /** Each agent gets the best result of the one before it, as in a real series. */
    private List<EvalCheck> checkWriting(IdeaCase testCase, Progress progress) {
        String name = testCase.mustMention();
        List<EvalCheck> checks = new ArrayList<>();
        Idea idea = Idea.of(testCase.idea());

        progress.step("Evals for " + name + ": writing and scoring stories");
        List<Story> stories = agents.storyWriter().write(idea, STORY_COUNT);
        StoryBatch batch = StoryBatch.rank(idea, agents.storyJudge().score(idea, stories));
        ScoredStory best = batch.stories().get(0);
        checks.add(new EvalCheck(name + ": the best story scores at least " + MIN_AVERAGE_SCORE,
                best.score().average() >= MIN_AVERAGE_SCORE,
                String.format(Locale.ROOT, "%.1f", best.score().average())));
        checks.add(new EvalCheck(name + ": the judge finds every story safe",
                batch.stories().size() == STORY_COUNT, batch.stories().size() + " of " + STORY_COUNT));
        checks.add(mentions(name, "the best story", best.story().body()));

        progress.step("Evals for " + name + ": writing episodes");
        EpisodePlan plan = attempt(checks, name + ": the episodes follow every rule",
                () -> agents.episodeWriter().write(new PickedStory(best.story().id(), best.story().title(),
                        best.story().logline(), best.story().body())));
        if (plan == null) {
            return checks;
        }
        String outline = plan.episodes().stream().map(episode -> episode.number() + ". " + episode.summary())
                .reduce("", (all, next) -> all + next + "\n");
        checks.add(mentions(name, "the outline", outline));

        progress.step("Evals for " + name + ": writing a screenplay");
        var first = plan.episodes().get(0);
        Screenplay screenplay = attempt(checks, name + ": the screenplay follows every rule",
                () -> agents.screenplayWriter().write(new EpisodeToFilm(first.id(), first.number(), first.title(),
                        first.summary(), first.cliffhanger(), outline)));
        if (screenplay != null) {
            int seconds = screenplay.totalSeconds();
            checks.add(new EvalCheck(
                    name + ": the screenplay lasts " + MIN_SECONDS + " to " + MAX_SECONDS + " seconds",
                    seconds >= MIN_SECONDS && seconds <= MAX_SECONDS, seconds + " s"));
        }
        return checks;
    }

    /** Agents check their own rules and give up after a second broken answer. That is a failed check, not a crash. */
    private static <T> T attempt(List<EvalCheck> checks, String question, Supplier<T> work) {
        try {
            T result = work.get();
            checks.add(new EvalCheck(question, true, ""));
            return result;
        } catch (ModelException e) {
            if (e.retryable()) {
                throw e; // the model was busy, which says nothing about quality
            }
            checks.add(new EvalCheck(question, false, e.getMessage()));
            return null;
        }
    }

    private static EvalCheck mentions(String name, String where, String text) {
        return new EvalCheck(name + ": " + where + " keeps the name", text.contains(name), "");
    }

    /** @param model the model these agents use, to compare runs */
    public record Agents(String model, StoryWriter storyWriter, StoryJudge storyJudge, EpisodeWriter episodeWriter,
                         ScreenplayWriter screenplayWriter) {
    }
}
