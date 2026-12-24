package com.kathareel.job;

import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.job.Job.Status;
import com.kathareel.modelgateway.application.ModelException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Takes waiting jobs and runs them in the background, a few at a time. */
public final class JobQueue {

    private static final System.Logger LOG = System.getLogger(JobQueue.class.getName());
    private static final int MAX_ATTEMPTS = 3;
    private static final int RECENT_LIMIT = 10;
    private static final Duration LOOK_FOR_WORK_EVERY = Duration.ofSeconds(1);
    private static final Duration HEARTBEAT_EVERY = Duration.ofSeconds(10);
    /** Several missed heartbeats, so a short hiccup does not start a job twice. */
    private static final Duration LOST_AFTER = Duration.ofSeconds(60);
    private static final Duration STOP_WAIT = Duration.ofSeconds(5);
    private static final Duration FIRST_WAIT = Duration.ofMinutes(1);

    private final JobRepository repository;
    private final Map<String, JobHandler> handlers;
    private final Consumer<Job> onFailure;
    private final String worker = "worker-" + UUID.randomUUID();
    private final ScheduledExecutorService threads;
    private final int workers;
    private volatile boolean stopping;

    /**
     * @param workers   how many jobs run at the same time
     * @param onFailure told about every job that failed for good; its error says why
     */
    public JobQueue(Database database, List<JobHandler> handlers, int workers, Consumer<Job> onFailure) {
        this.repository = new JobRepository(database);
        this.handlers = handlers.stream().collect(Collectors.toMap(JobHandler::kind, Function.identity()));
        this.onFailure = onFailure;
        this.workers = workers;
        this.threads = Executors.newScheduledThreadPool(workers + 1,
                Thread.ofPlatform().daemon().name("job-", 1).factory());
    }

    public void start() {
        for (int i = 0; i < workers; i++) {
            threads.scheduleWithFixedDelay(() -> safely(this::runWaitingJobs),
                    0, LOOK_FOR_WORK_EVERY.toMillis(), TimeUnit.MILLISECONDS);
        }
        threads.scheduleWithFixedDelay(() -> safely(this::keepAlive),
                0, HEARTBEAT_EVERY.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Puts unfinished jobs back in the queue, so they go on after a restart. */
    public void stop() {
        stopping = true;
        threads.shutdownNow();
        waitForThreads(); // otherwise a thread could take a job just after the release
        safely(() -> repository.release(worker));
    }

    public Job add(String kind, UUID subjectId, String title, String createdBy) {
        if (!handlers.containsKey(kind)) {
            throw new IllegalArgumentException("Nothing can do a job of kind " + kind + ".");
        }
        Job job = repository.add(kind, subjectId, title, createdBy, Trace.current());
        LOG.log(System.Logger.Level.INFO, "Queued job {0}: {1}", job.id(), title);
        return job;
    }

    /** The jobs of one person: waiting and running ones first, then the latest finished ones. */
    public List<Job> findRecent(String createdBy) {
        return repository.findRecent(createdBy, RECENT_LIMIT);
    }

    /** A running job stops before its next step. Everything it finished stays. */
    public void cancel(UUID jobId) {
        if (!repository.cancel(jobId)) {
            throw new IllegalArgumentException("This job is not running any more.");
        }
    }

    private void waitForThreads() {
        try {
            threads.awaitTermination(STOP_WAIT.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void runWaitingJobs() {
        while (!stopping) {
            Job job = repository.takeNext(worker).orElse(null);
            if (job == null) {
                return;
            }
            run(job);
        }
    }

    private void run(Job job) {
        Trace.resume(job.traceId());
        LOG.log(System.Logger.Level.INFO, "Started job {0}: {1}", job.id(), job.title());
        try {
            handlers.get(job.kind()).run(job.subjectId(), step -> {
                LOG.log(System.Logger.Level.INFO, step);
                if (stopping || !repository.saveStep(job.id(), worker, step)) {
                    throw new JobStoppedException();
                }
            });
            repository.finish(job.id(), worker, Status.DONE, "");
            LOG.log(System.Logger.Level.INFO, "Finished job {0}", job.id());
        } catch (JobStoppedException e) {
            LOG.log(System.Logger.Level.INFO, "Stopped job {0}", job.id());
        } catch (RuntimeException e) {
            handleFailure(job, e);
        }
    }

    private void handleFailure(Job job, RuntimeException problem) {
        if (stopping) {
            return; // the tool was interrupted because the app is closing; stop() puts the job back
        }
        String message = problem.getMessage() == null ? problem.toString() : problem.getMessage();
        boolean canHelp = problem instanceof ModelException e && e.retryable();
        if (canHelp && job.attempts() < MAX_ATTEMPTS) {
            Duration wait = FIRST_WAIT.multipliedBy(job.attempts());
            LOG.log(System.Logger.Level.WARNING, "Job {0} goes on in {1} seconds: {2}",
                    job.id(), wait.toSeconds(), message);
            repository.tryLater(job.id(), worker, "Trying again soon. " + message, wait);
            return;
        }
        LOG.log(System.Logger.Level.ERROR, "Job " + job.id() + " failed", problem);
        repository.finish(job.id(), worker, Status.FAILED, message);
        onFailure.accept(new Job(job.id(), job.kind(), job.subjectId(), job.title(), Status.FAILED, job.step(),
                job.attempts(), message, job.createdBy(), job.traceId(), job.createdAt()));
    }

    private void keepAlive() {
        repository.heartbeat(worker);
        int rescued = repository.rescueLost(LOST_AFTER, MAX_ATTEMPTS);
        if (rescued > 0) {
            LOG.log(System.Logger.Level.WARNING, "Put {0} lost jobs back in the queue", rescued);
        }
    }

    /** A timer that throws never runs again, so problems such as a closed database are only logged. */
    private static void safely(Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The job queue has a problem: {0}", e.getMessage());
        }
    }
}
