CREATE TABLE episodes (
    id          uuid PRIMARY KEY,
    story_id    uuid        NOT NULL REFERENCES stories (id),
    number      smallint    NOT NULL CHECK (number > 0),
    title       text        NOT NULL,
    summary     text        NOT NULL,
    cliffhanger text        NOT NULL DEFAULT '',
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (story_id, number)
);
