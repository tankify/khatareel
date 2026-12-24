-- Which voice each speaker of a story has, in every episode.
CREATE TABLE voice_roles (
    story_id uuid NOT NULL REFERENCES stories (id),
    speaker  text NOT NULL,
    voice    text NOT NULL,
    PRIMARY KEY (story_id, speaker)
);

-- The spoken line of a shot, with what it was made from.
CREATE TABLE recordings (
    shot_id      uuid PRIMARY KEY REFERENCES shots (id) ON DELETE CASCADE,
    audio        text        NOT NULL,
    milliseconds integer     NOT NULL CHECK (milliseconds > 0),
    line         text        NOT NULL,
    voice        text        NOT NULL,
    recorded_at  timestamptz NOT NULL DEFAULT now()
);
