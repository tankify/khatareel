-- Long work that runs in the background. Any copy of the app can take a waiting job.
CREATE TABLE jobs (
    id           uuid PRIMARY KEY,
    kind         text        NOT NULL,
    subject_id   uuid        NOT NULL,
    title        text        NOT NULL,
    status       text        NOT NULL CHECK (status IN ('WAITING', 'RUNNING', 'DONE', 'FAILED', 'CANCELLED')),
    step         text        NOT NULL DEFAULT '',
    attempts     smallint    NOT NULL DEFAULT 0,
    error        text        NOT NULL DEFAULT '',
    created_by   text        NOT NULL,
    trace_id     text        NOT NULL,
    worker       text        NOT NULL DEFAULT '',
    heartbeat_at timestamptz,
    run_after    timestamptz NOT NULL DEFAULT now(),
    created_at   timestamptz NOT NULL DEFAULT now(),
    finished_at  timestamptz
);

-- The same work cannot be queued twice at the same time.
CREATE UNIQUE INDEX jobs_one_at_a_time ON jobs (kind, subject_id) WHERE status IN ('WAITING', 'RUNNING');
CREATE INDEX jobs_waiting ON jobs (run_after) WHERE status = 'WAITING';
CREATE INDEX jobs_newest_first ON jobs (created_at DESC);
