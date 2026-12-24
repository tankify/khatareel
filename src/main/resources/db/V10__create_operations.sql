-- Timed pieces of work, found by trace ID. Old ones are removed when the app starts.
CREATE TABLE spans (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trace_id     text        NOT NULL,
    name         text        NOT NULL,
    started_at   timestamptz NOT NULL,
    milliseconds bigint      NOT NULL,
    error        text        NOT NULL DEFAULT ''
);

CREATE INDEX spans_of_trace ON spans (trace_id, started_at);
CREATE INDEX spans_by_time ON spans (started_at);

CREATE TABLE alerts (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subject    text        NOT NULL,
    message    text        NOT NULL,
    trace_id   text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX alerts_newest_first ON alerts (created_at DESC);

CREATE TABLE eval_runs (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    model      text        NOT NULL,
    passed     smallint    NOT NULL,
    total      smallint    NOT NULL,
    results    jsonb       NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
