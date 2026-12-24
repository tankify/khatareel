package com.kathareel.job;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.database.TestDatabase;
import com.kathareel.job.Job.Status;
import com.kathareel.modelgateway.application.ModelException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

class JobQueueTest {

    private static final UUID SUBJECT = UUID.randomUUID();

    private final List<Job> failures = new CopyOnWriteArrayList<>();

    @Test
    void runsAJobInTheTraceOfTheClick() {
        TestDatabase.use(database -> {
            List<String> traces = new CopyOnWriteArrayList<>();
            JobQueue queue = queue(database, (subject, progress) -> {
                progress.step("half way");
                traces.add(Trace.current());
            });
            Trace.resume("click123");
            Job first = queue.add("TEST", SUBJECT, "Test", "Chirag");
            Job second = queue.add("TEST", SUBJECT, "Test", "Chirag");
            assertEquals(first.id(), second.id());

            runUntil(queue, () -> statusOf(queue) == Status.DONE);

            assertEquals(List.of("click123"), traces);
            assertEquals("half way", queue.findRecent("Chirag").get(0).step());
        });
    }

    @Test
    void aFailureIsReportedAndABusyModelIsTriedAgainLater() {
        TestDatabase.use(database -> {
            JobQueue broken = queue(database, (subject, progress) -> {
                throw new IllegalArgumentException("no story");
            });
            broken.add("TEST", SUBJECT, "Broken", "Chirag");
            runUntil(broken, () -> statusOf(broken) == Status.FAILED && !failures.isEmpty());
            assertEquals("no story", failures.get(0).error());

            JobQueue busy = queue(database, (subject, progress) -> {
                throw new ModelException("busy", true);
            });
            busy.add("TEST", SUBJECT, "Busy", "Chirag");
            runUntil(busy, () -> busy.findRecent("Chirag").get(0).step().contains("Trying again"));
            assertEquals(Status.WAITING, statusOf(busy));
            assertEquals(1, failures.size());
        });
    }

    @Test
    void cancellingStopsBeforeTheNextStep() {
        TestDatabase.use(database -> {
            CountDownLatch started = new CountDownLatch(1);
            CountDownLatch cancelled = new CountDownLatch(1);
            List<String> steps = new CopyOnWriteArrayList<>();
            JobQueue queue = queue(database, (subject, progress) -> {
                progress.step("one");
                started.countDown();
                await(cancelled);
                progress.step("two");
                steps.add("two");
            });
            Job job = queue.add("TEST", SUBJECT, "Test", "Chirag");
            queue.start();
            await(started);
            queue.cancel(job.id());
            cancelled.countDown();
            waitFor(() -> statusOf(queue) == Status.CANCELLED);
            queue.stop();

            assertTrue(steps.isEmpty());
            assertTrue(failures.isEmpty());
        });
    }

    @Test
    void anotherWorkerGoesOnAfterTheAppStopsOrCrashes() {
        TestDatabase.use(database -> {
            CountDownLatch started = new CountDownLatch(1);
            JobQueue closing = queue(database, (subject, progress) -> {
                started.countDown();
                await(new CountDownLatch(1));
            });
            closing.add("TEST", SUBJECT, "Test", "Chirag");
            closing.start();
            await(started);
            closing.stop();
            assertEquals(Status.WAITING, statusOf(closing));

            // A crash leaves the job RUNNING with an old heartbeat.
            JobRepository repository = new JobRepository(database);
            Job lost = repository.takeNext("crashed worker").orElseThrow();
            assertEquals(1, lost.attempts());
            assertEquals(0, repository.rescueLost(Duration.ofSeconds(60), 3));
            assertEquals(1, repository.rescueLost(Duration.ofSeconds(-1), 3));
            assertEquals(false, repository.saveStep(lost.id(), "crashed worker", "too late"));
            assertEquals(2, repository.takeNext("new worker").orElseThrow().attempts());
        });
    }

    @Test
    void twoCopiesOfTheAppNeverRunTheSameJob() {
        TestDatabase.use(database -> {
            Set<UUID> done = ConcurrentHashMap.newKeySet();
            List<UUID> all = new CopyOnWriteArrayList<>();
            BiConsumer<UUID, JobHandler.Progress> work = (subject, progress) -> {
                done.add(subject);
                all.add(subject);
            };
            JobQueue one = queue(database, work);
            JobQueue two = queue(database, work);
            for (int i = 0; i < 30; i++) {
                one.add("TEST", UUID.randomUUID(), "Test", "Chirag");
            }
            two.start();
            runUntil(one, () -> all.size() >= 30);
            two.stop();

            assertEquals(30, done.size());
            assertEquals(30, all.size());
        });
    }

    private JobQueue queue(Database database, BiConsumer<UUID, JobHandler.Progress> work) {
        JobHandler handler = new JobHandler() {
            @Override
            public String kind() {
                return "TEST";
            }

            @Override
            public void run(UUID subjectId, Progress progress) {
                work.accept(subjectId, progress);
            }
        };
        return new JobQueue(database, List.of(handler), 2, failures::add);
    }

    private static Status statusOf(JobQueue queue) {
        return queue.findRecent("Chirag").get(0).status();
    }

    private static void runUntil(JobQueue queue, BooleanSupplier finished) {
        queue.start();
        waitFor(finished);
        queue.stop();
    }

    private static void waitFor(BooleanSupplier finished) {
        long end = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!finished.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "This took too long");
            sleep();
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException("interrupted", e);
        }
    }
}
