package com.kathareel.evaluation;

import com.kathareel.job.JobApi.JobView;
import com.kathareel.job.JobQueue;
import com.kathareel.web.Role;
import com.kathareel.web.Visitor;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.stream.IntStream;

/** Lets the admin run evals and compare the results. */
public final class EvalApi implements WebFeature {

    private final JobQueue queue;
    private final EvalRepository repository;

    public EvalApi(JobQueue queue, EvalRepository repository) {
        this.queue = queue;
        this.repository = repository;
    }

    @Override
    public void addTo(WebServer server) {
        server.getAs("/api/evals", Role.ADMIN, visitor -> recent());
        server.postAs("/api/evals/run", Role.ADMIN, RunRequest.class, this::run);
    }

    private JobView run(Visitor visitor, RunRequest request) {
        if (request.size() == null) {
            throw new IllegalArgumentException("The request needs a size: QUICK or FULL.");
        }
        String title = request.size() == EvalSize.QUICK ? "Quick check of the agents" : "Full check of the agents";
        return JobView.of(queue.add(request.size().kind(), RunEvals.SUBJECT, title, visitor.name()));
    }

    private List<RunView> recent() {
        List<EvalRun> runs = repository.findRecent();
        return IntStream.range(0, runs.size())
                .mapToObj(i -> RunView.of(runs.get(i), runs.subList(i + 1, runs.size())))
                .toList();
    }

    record RunRequest(EvalSize size) {
    }

    /** @param changes what is different from the last run of the same kind; null when there was none */
    record RunView(String createdAt, EvalSize size, String model, int passed, int total, int skipped,
                   Double storyScore, Double listeningScore, List<EvalCheck> failed, List<String> changes) {

        static RunView of(EvalRun run, List<EvalRun> earlier) {
            List<String> changes = earlier.stream().filter(run::isLike).findFirst()
                    .map(run::changesSince)
                    .orElse(null);
            return new RunView(run.createdAt(), run.size(), run.model(), run.passed(), run.checks().size(),
                    run.skipped(), run.storyScore(), run.listeningScore(),
                    run.checks().stream().filter(check -> !check.passed()).toList(), changes);
        }
    }
}
