package com.kathareel.monitor;

import com.kathareel.config.Span;
import com.kathareel.monitor.Health.Check;
import com.kathareel.web.Role;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import com.kathareel.web.WebServer.Reply;
import java.util.List;
import java.util.Map;

/** Health for tools that watch the app, and everything else for the admin. */
public final class MonitorApi implements WebFeature {

    private final Health health;
    private final Metrics metrics;
    private final Alerts alerts;
    private final SpanRepository spans;

    public MonitorApi(Health health, Metrics metrics, Alerts alerts, SpanRepository spans) {
        this.health = health;
        this.metrics = metrics;
        this.alerts = alerts;
        this.spans = spans;
    }

    @Override
    public void addTo(WebServer server) {
        server.openGet("/health/live", () -> new Reply(200, Map.of("status", "UP")));
        server.openGet("/health/ready", this::ready);
        server.getAs("/api/monitor", Role.ADMIN, visitor -> new Overview(
                health.checks(), metrics.summaries(), alerts.findRecent().stream().map(AlertView::of).toList()));
        server.getByText("/api/monitor/trace", Role.ADMIN, "id",
                traceId -> spans.findByTrace(traceId).stream().map(SpanView::of).toList());
        server.getText("/metrics", Role.ADMIN, metrics::prometheus);
    }

    /** Says only yes or no, because it needs no sign-in. */
    private Reply ready() {
        boolean ready = Health.isReady(health.checks());
        return new Reply(ready ? 200 : 503, Map.of("status", ready ? "UP" : "DOWN"));
    }

    record Overview(List<Check> checks, List<Metrics.Summary> work, List<AlertView> alerts) {
    }

    record AlertView(String subject, String message, String traceId, String createdAt) {

        static AlertView of(Alert alert) {
            return new AlertView(alert.subject(), alert.message(), alert.traceId(), alert.createdAt().toString());
        }
    }

    record SpanView(String name, String startedAt, long milliseconds, String error) {

        static SpanView of(Span span) {
            return new SpanView(span.name(), span.startedAt().toString(), span.milliseconds(), span.error());
        }
    }
}
