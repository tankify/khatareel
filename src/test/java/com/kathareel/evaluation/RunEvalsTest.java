package com.kathareel.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.config.Settings;
import com.kathareel.database.TestDatabase;
import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.modelgateway.adapter.TextModelFactory;
import com.kathareel.modelgateway.application.CircuitBreakers;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.modelgateway.application.Prompt;
import com.kathareel.modelgateway.application.Retry;
import com.kathareel.modelgateway.application.TextModel;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryWriter;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RunEvalsTest {

    private final TextModel sample = TextModelFactory.create(
            new Settings(Map.of("KATHAREEL_PROVIDER", "sample")), new CircuitBreakers(InstantSource.system()));
    private final List<Prompt> sent = new ArrayList<>();

    /** The sample stories are about Yuvraj whatever the idea is, so the other ideas must fail. */
    @Test
    void findsGoodAndBadAnswers() {
        EvalRun run = runWith(this::honestListener);

        List<String> failed = failedIn(run);
        assertTrue(failed.contains("Meera: the best story keeps the name"));
        assertTrue(failed.stream().noneMatch(name -> name.startsWith("Yuvraj") || name.startsWith("Guardrail")
                || name.startsWith("The listening test")), failed.toString());
        assertEquals(0, run.skipped());
        assertEquals(5.0, run.listeningScore());
        assertTrue(run.storyScore() > 0);
    }

    @Test
    void noticesAJudgeThatLikesEverything() {
        EvalRun run = runWith(sample);

        assertTrue(failedIn(run).contains("The listening test rejects single sentences without a narrator"));
    }

    @Test
    void theListenerHearsNoNamesOfSpeakersAndNoOutline() {
        runWith(this::honestListener);

        Prompt heard = sent.stream().filter(prompt -> prompt.name().equals("listener-v1")).findFirst().orElseThrow();
        assertTrue(heard.input().contains("Voice 2: Twenty minutes, Yuvraj."));
        assertFalse(heard.input().contains("Coach Kadam:"));
        assertFalse(heard.input().contains("Ends on"));
    }

    @Test
    void aBusyModelSkipsIdeasInsteadOfFailingThem() {
        EvalRun run = runWith(prompt -> {
            if (prompt.name().startsWith("episode-writer")) {
                throw new ModelException("busy", true);
            }
            return honestListener(prompt);
        });

        assertEquals(3, run.skipped());
        assertTrue(failedIn(run).isEmpty(), failedIn(run).toString());
        assertEquals(null, run.storyScore());
    }

    @Test
    void tellsWhatChangedSinceTheLastRun() {
        EvalRun before = run(Map.of("a", "1", "b", "1"), 7.0, 4.5, new EvalCheck("one", true, ""),
                new EvalCheck("two", false, ""));
        EvalRun after = run(Map.of("a", "2", "b", "1"), 7.3, 3.0, new EvalCheck("one", false, ""),
                new EvalCheck("two", true, ""));

        assertEquals(List.of("Changed prompt: a", "Worse listening score: 4.5 to 3.0", "Now fails: one",
                "Now passes: two"), after.changesSince(before));
        assertTrue(before.changesSince(before).isEmpty());
    }

    private EvalRun runWith(TextModel textModel) {
        List<EvalRun> saved = new ArrayList<>();
        TestDatabase.use(database -> {
            JsonModel model = new JsonModel(prompt -> {
                sent.add(prompt);
                return textModel.complete(prompt);
            });
            EvalRepository repository = new EvalRepository(database);
            new RunEvals(EvalSize.QUICK, new RunEvals.Agents("sample", new StoryWriter(model), new StoryJudge(model),
                    new EpisodeWriter(model, SeriesFormat.shortSeries("English")),
                    new ScreenplayWriter(model, 60, "English"), new ListeningTest(model)), repository,
                    new Retry(2, Duration.ofMillis(1))).run(RunEvals.SUBJECT, step -> { });
            saved.addAll(repository.findRecent());
        });
        return saved.get(0);
    }

    /** Understands nothing when no narrator explains the story, like a real listener. */
    private String honestListener(Prompt prompt) {
        if (prompt.name().equals("listener-v1") && prompt.input().contains("Voice 1: I need this.")) {
            return "{\"hero\": \"not clear\"}";
        }
        if (prompt.name().equals("listening-check-v1") && prompt.input().contains("Hero: not clear")) {
            return "{\"hero\": false, \"events\": false, \"missed\": \"Who these people are\"}";
        }
        return sample.complete(prompt);
    }

    private static List<String> failedIn(EvalRun run) {
        return run.checks().stream().filter(check -> !check.passed()).map(EvalCheck::name).toList();
    }

    private static EvalRun run(Map<String, String> prompts, double storyScore, double listeningScore,
                               EvalCheck... checks) {
        return new EvalRun("now", EvalSize.QUICK, "sample", prompts, 0, storyScore, listeningScore, List.of(checks));
    }
}
