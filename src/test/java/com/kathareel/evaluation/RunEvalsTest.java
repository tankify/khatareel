package com.kathareel.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.SampleModels;
import com.kathareel.database.TestDatabase;
import com.kathareel.episode.application.EpisodeWriter;
import com.kathareel.episode.domain.SeriesFormat;
import com.kathareel.evaluation.EvalRepository.EvalRun;
import com.kathareel.modelgateway.application.JsonModel;
import com.kathareel.screenplay.application.ScreenplayWriter;
import com.kathareel.story.application.StoryJudge;
import com.kathareel.story.application.StoryWriter;
import java.util.List;
import org.junit.jupiter.api.Test;

class RunEvalsTest {

    /** The sample stories are about Yuvraj whatever the idea is, so the case about Meera must fail. */
    @Test
    void findsGoodAndBadAnswersAndSavesThem() {
        TestDatabase.use(database -> {
            JsonModel model = SampleModels.text();
            EvalRepository repository = new EvalRepository(database);
            RunEvals evals = new RunEvals(new RunEvals.Agents("sample", new StoryWriter(model), new StoryJudge(model),
                    new EpisodeWriter(model, SeriesFormat.shortSeries("English")),
                    new ScreenplayWriter(model, 60, "English")), repository);

            evals.run(RunEvals.SUBJECT, step -> { });

            EvalRun run = repository.findRecent().get(0);
            List<String> failed = run.checks().stream().filter(check -> !check.passed()).map(EvalCheck::name).toList();
            assertEquals(run.total() - failed.size(), run.passed());
            assertTrue(failed.contains("Meera: the best story keeps the name"));
            assertTrue(failed.stream().noneMatch(name -> name.startsWith("Yuvraj") || name.startsWith("Guardrail")),
                    failed.toString());
        });
    }
}
