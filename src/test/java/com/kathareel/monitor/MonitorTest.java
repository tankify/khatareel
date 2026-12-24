package com.kathareel.monitor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.ManualClock;
import com.kathareel.config.Span;
import com.kathareel.config.Trace;
import com.kathareel.database.Database;
import com.kathareel.database.TestDatabase;
import com.kathareel.modelgateway.application.CircuitBreaker;
import com.kathareel.modelgateway.application.CircuitBreakers;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class MonitorTest {

    private static final Path FOLDER = Path.of(System.getProperty("java.io.tmpdir"));

    private final ManualClock clock = new ManualClock();

    @Test
    void metricsShowSpeedAndFailures() {
        Metrics metrics = new Metrics();
        for (int i = 1; i <= 100; i++) {
            metrics.record(new Span("trace", "a \"model\"", Instant.now(), i, i > 98 ? "broken" : ""));
        }

        assertEquals(new Metrics.Summary("a \"model\"", 100, 2, 50, 95), metrics.summaries().get(0));
        assertTrue(metrics.prometheus().contains("kathareel_failures_total{work=\"a \\\"model\\\"\"} 2"));
        assertTrue(metrics.prometheus().contains("quantile=\"0.95\"} 0.095"));
    }

    @Test
    void spansAreFoundByTheirTrace() {
        TestDatabase.use(database -> {
            SpanRepository repository = new SpanRepository(database);
            Trace.sendSpansTo(repository::save);
            try {
                Trace.resume("trace-a");
                Trace.span("works", () -> "fine");
                assertThrows(IllegalStateException.class, () -> Trace.span("breaks", () -> {
                    throw new IllegalStateException("why");
                }));
                Trace.resume("trace-b");
                Trace.span("other", () -> "fine");
            } finally {
                Trace.sendSpansTo(span -> { });
            }

            List<Span> spans = repository.findByTrace("trace-a");
            assertEquals(List.of("works", "breaks"), spans.stream().map(Span::name).toList());
            assertFalse(spans.get(0).failed());
            assertEquals("why", spans.get(1).error());
        });
    }

    @Test
    void healthKnowsTheDifferenceBetweenNeededAndUseful() {
        TestDatabase.use(database -> {
            CircuitBreakers breakers = new CircuitBreakers(clock);
            CircuitBreaker model = breakers.create("a model", 1, Duration.ofMinutes(1));
            Health health = new Health(database, FOLDER, breakers);
            model.failed();
            assertTrue(Health.isReady(health.checks()));
            assertFalse(health.checks().get(2).healthy());

            Database closed = new Database("jdbc:postgresql://localhost:1/nothing", "nobody", "");
            assertFalse(Health.isReady(new Health(closed, FOLDER, breakers).checks()));
        });
    }

    @Test
    void aProblemIsSentOnceAndSavedEvenWhenAChannelIsBroken() {
        TestDatabase.use(database -> {
            BlockingQueue<Alert> sent = new LinkedBlockingQueue<>();
            AlertChannel broken = alert -> {
                throw new IllegalStateException("no network");
            };
            Alerts alerts = new Alerts(database, List.of(broken, sent::add), clock);
            CircuitBreakers breakers = new CircuitBreakers(clock);
            breakers.create("a model", 1, Duration.ofHours(1)).failed();
            Watchman watchman = new Watchman(new Health(database, FOLDER, breakers), alerts);

            watchman.look();
            watchman.look();
            assertEquals("a model has a problem", next(sent).subject());
            clock.advance(Duration.ofMinutes(16));
            watchman.look();
            next(sent);

            assertTrue(sent.isEmpty());
            assertEquals(2, alerts.findRecent().size());
        });
    }

    private static Alert next(BlockingQueue<Alert> sent) {
        try {
            Alert alert = sent.poll(5, TimeUnit.SECONDS);
            assertTrue(alert != null, "No alert came");
            return alert;
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
