package com.kathareel.job;

import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;

/** Shows background jobs on the web screen, and cancels them. */
public final class JobApi implements WebFeature {

    private final JobQueue queue;

    public JobApi(JobQueue queue) {
        this.queue = queue;
    }

    @Override
    public void addTo(WebServer server) {
        server.get("/api/jobs", this::recent);
        server.post("/api/jobs/cancel", CancelRequest.class, this::cancel);
    }

    private List<JobView> recent() {
        return queue.findRecent().stream().map(JobView::of).toList();
    }

    private List<JobView> cancel(CancelRequest request) {
        if (request.jobId() == null) {
            throw new IllegalArgumentException("The request needs a jobId.");
        }
        queue.cancel(request.jobId());
        return recent();
    }

    record CancelRequest(UUID jobId) {
    }

    /** What the screen receives about a job. */
    public record JobView(UUID id, String kind, UUID subjectId, String title, Job.Status status, String step,
                          String error, String createdBy, String traceId) {

        public static JobView of(Job job) {
            return new JobView(job.id(), job.kind(), job.subjectId(), job.title(), job.status(), job.step(),
                    job.error(), job.createdBy(), job.traceId());
        }
    }
}
