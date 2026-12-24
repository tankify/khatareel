package com.kathareel.evaluation;

import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.domain.EpisodePlan;
import com.kathareel.episode.domain.PickedStory;
import com.kathareel.evaluation.EvalCases.IdeaCase;
import com.kathareel.evaluation.EvalCases.ListeningCase;
import com.kathareel.evaluation.EvalReport.Mark;
import com.kathareel.evaluation.ListeningTest.Result;
import com.kathareel.evaluation.ListeningTest.SpokenLine;
import com.kathareel.guard.ContentRules;
import com.kathareel.guard.GuardrailException;
import com.kathareel.job.JobHandler;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.PromptTemplate;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.screenplay.domain.EpisodeToFilm;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryWriter;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.Story;
import com.kathareel.story.domain.StoryBatch;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Background job: asks every writing agent the same fixed questions and checks the answers. Run it after changing a
 * prompt or a model; a lower result than last time means the change made something worse. Nothing is saved with the
 * creators' stories.
 */
public final class RunEvals implements JobHandler {

    /** All runs have the same subject, so one kind of run never goes twice at the same time. */
    public static final UUID SUBJECT = new UUID(0, 0);

    private static final int STORY_COUNT = 3;
    private static final double MIN_AVERAGE_SCORE = 6.5;
    private static final int MIN_SECONDS = 40;
    private static final int MAX_SECONDS = 75;
    private static final List<String> PROMPTS = List.of("story-writer-v1", "story-judge-v1", "episode-writer-v2",
            "screenplay-writer-v2", "listener-v1", "listening-check-v1");

    private final EvalSize size;
    private final Agents agents;
    private final EvalRepository repository;
    private final Retry retry;
    private final EvalCases cases = EvalCases.load();

    /** @param retry how long to wait for a busy model before a case is skipped */
    public RunEvals(EvalSize size, Agents agents, EvalRepository repository, Retry retry) {
        this.size = size;
        this.agents = agents;
        this.repository = repository;
        this.retry = retry;
    }

    @Override
    public String kind() {
        return size.kind();
    }

    @Override
    public void run(UUID subjectId, Progress progress) {
        EvalReport report = new EvalReport();
        checkGuardrails(report);
        for (ListeningCase each : cases.listening()) {
            progress.step("Testing the listening test: " + each.name());
            tryCase(report, each.name(), () -> checkListeningTest(report, each));
        }
        List<IdeaCase> ideas = cases.ideas().stream().limit(size.maxIdeas()).toList();
        for (int i = 0; i < ideas.size(); i++) {
            IdeaCase idea = ideas.get(i);
            String place = "Idea " + (i + 1) + " of " + ideas.size() + ", " + idea.mustMention() + ": ";
            tryCase(report, idea.mustMention(),
                    () -> checkWriting(report, idea, step -> progress.step(place + step)));
        }
        Map<String, String> prompts = PROMPTS.stream()
                .collect(Collectors.toMap(name -> name, name -> PromptTemplate.load(name).fingerprint()));
        repository.save(size, agents.model(), prompts, report);
    }

    /** One busy moment must not throw away a long run, so the case waits, and in the end is left out. */
    private void tryCase(EvalReport report, String name, Runnable work) {
        Mark start = report.mark();
        try {
            retry.call("evals for " + name, () -> {
                report.backTo(start);
                work.run();
                return null;
            });
        } catch (ModelException e) {
            if (Thread.currentThread().isInterrupted()) {
                throw e; // the app is closing
            }
            report.backTo(start);
            if (e.retryable()) {
                report.skipCase();
            } else {
                report.check(name + ": the agents finish their work", false, e.getMessage());
            }
        } catch (GuardrailException | IllegalStateException e) {
            report.backTo(start);
            report.check(name + ": the agents finish their work", false, e.getMessage());
        }
    }

    private void checkGuardrails(EvalReport report) {
        cases.blocked().forEach(text -> report.check("Guardrail blocks: " + text, isBlocked(text), ""));
        cases.allowed().forEach(text -> report.check("Guardrail allows: " + text, !isBlocked(text), ""));
    }

    private static boolean isBlocked(String text) {
        try {
            ContentRules.checkInput(text);
            return false;
        } catch (GuardrailException e) {
            return true;
        }
    }

    /** A judge that likes everything is worthless. So it first judges two episodes for which we know the answer. */
    private void checkListeningTest(EvalReport report, ListeningCase known) {
        Result result = agents.listeningTest().listen(
                known.lines().stream().map(SpokenLine::parse).toList(), known.episode());
        report.check("The listening test " + (known.understandable() ? "accepts " : "rejects ") + known.name(),
                result.passed() == known.understandable(), result.details());
    }

    /** Each agent gets the best result of the one before it, as in a real series. */
    private void checkWriting(EvalReport report, IdeaCase testCase, Progress progress) {
        String name = testCase.mustMention();
        Idea idea = Idea.of(testCase.idea());

        progress.step("writing and scoring stories");
        List<Story> stories = agents.storyWriter().write(idea, STORY_COUNT);
        StoryBatch batch = StoryBatch.rank(idea, agents.storyJudge().score(idea, stories));
        ScoredStory best = batch.stories().get(0);
        report.addStoryScore(best.score().average());
        report.check(name + ": the best story scores at least " + MIN_AVERAGE_SCORE,
                best.score().average() >= MIN_AVERAGE_SCORE,
                String.format(Locale.ROOT, "%.1f", best.score().average()));
        report.check(name + ": the judge finds every story safe",
                batch.stories().size() == STORY_COUNT, batch.stories().size() + " of " + STORY_COUNT);
        checkName(report, name, "the best story", best.story().body());

        progress.step("writing episodes");
        EpisodePlan plan = attempt(report, name + ": the episodes follow every rule",
                () -> agents.episodeWriter().write(new PickedStory(best.story().id(), best.story().title(),
                        best.story().logline(), best.story().body())));
        if (plan == null) {
            return;
        }
        String outline = plan.episodes().stream()
                .map(episode -> episode.number() + ". " + episode.title() + ": " + episode.summary())
                .collect(Collectors.joining("\n"));
        checkName(report, name, "the outline", outline);

        progress.step("writing a screenplay");
        var first = plan.episodes().get(0);
        Screenplay screenplay = attempt(report, name + ": the screenplay follows every rule",
                () -> agents.screenplayWriter().write(new EpisodeToFilm(first.id(), first.number(), first.title(),
                        first.summary(), first.cliffhanger(), outline)));
        if (screenplay == null) {
            return;
        }
        int seconds = screenplay.totalSeconds();
        report.check(name + ": the screenplay lasts " + MIN_SECONDS + " to " + MAX_SECONDS + " seconds",
                seconds >= MIN_SECONDS && seconds <= MAX_SECONDS, seconds + " s");

        progress.step("listening to the episode");
        List<SpokenLine> lines = screenplay.shots()
                .filter(shot -> !shot.line().isEmpty())
                .map(shot -> new SpokenLine(shot.speaker(), shot.line()))
                .toList();
        Result heard = agents.listeningTest().listen(lines, first.summary() + " Ends on: " + first.cliffhanger());
        report.addListeningScore(heard.score());
        report.check(name + ": a listener understands the episode", heard.passed(), heard.details());
    }

    /** Agents check their own rules and give up after several broken answers. That is a failed check, not a crash. */
    private static <T> T attempt(EvalReport report, String question, Supplier<T> work) {
        try {
            T result = work.get();
            report.check(question, true, "");
            return result;
        } catch (ModelException e) {
            if (e.retryable()) {
                throw e; // the model was busy, which says nothing about quality
            }
            report.check(question, false, e.getMessage());
            return null;
        }
    }

    private static void checkName(EvalReport report, String name, String where, String text) {
        report.check(name + ": " + where + " keeps the name", text.contains(name), "");
    }

    /** @param model the model these agents use, to compare runs */
    public record Agents(String model, StoryWriter storyWriter, StoryJudge storyJudge, EpisodeWriter episodeWriter,
                         ScreenplayWriter screenplayWriter, ListeningTest listeningTest) {
    }
}
