-- The finished video of an episode. The fingerprint says which pictures, voices and words are in it.
CREATE TABLE videos (
    episode_id   uuid PRIMARY KEY REFERENCES episodes (id) ON DELETE CASCADE,
    file         text        NOT NULL,
    milliseconds integer     NOT NULL CHECK (milliseconds > 0),
    fingerprint  text        NOT NULL,
    made_at      timestamptz NOT NULL DEFAULT now()
);
