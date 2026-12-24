-- What the app logged, found by trace ID. The same lines are in data/logs. Old ones are removed when the app starts.
CREATE TABLE log_lines (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    logged_at timestamptz NOT NULL,
    level     text        NOT NULL,
    trace_id  text        NOT NULL,
    source    text        NOT NULL,
    message   text        NOT NULL,
    error     text        NOT NULL DEFAULT ''
);

CREATE INDEX log_lines_of_trace ON log_lines (trace_id, id);
CREATE INDEX log_lines_by_time ON log_lines (logged_at);
CREATE INDEX log_lines_problems ON log_lines (id DESC) WHERE level IN ('WARNING', 'SEVERE');
