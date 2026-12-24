package com.kathareel.evaluation;

import com.kathareel.job.JobApi.JobView;
import com.kathareel.job.JobQueue;
import com.kathareel.web.Role;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;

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
        server.getAs("/api/evals", Role.ADMIN, visitor -> repository.findRecent());
        server.postAs("/api/evals/run", Role.ADMIN, RunRequest.class, (visitor, request) -> JobView.of(
                queue.add(RunEvals.KIND, RunEvals.SUBJECT, "Quality checks of the agents", visitor.name())));
    }

    record RunRequest() {
    }
}
