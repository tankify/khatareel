-- Writing a new outline removes the old episodes, and their screenplays go with them.
CREATE TABLE scenes (
    id          uuid PRIMARY KEY,
    episode_id  uuid     NOT NULL REFERENCES episodes (id) ON DELETE CASCADE,
    number      smallint NOT NULL CHECK (number > 0),
    place       text     NOT NULL,
    time_of_day text     NOT NULL DEFAULT '',
    UNIQUE (episode_id, number)
);

CREATE TABLE shots (
    id         uuid PRIMARY KEY,
    scene_id   uuid        NOT NULL REFERENCES scenes (id) ON DELETE CASCADE,
    number     smallint    NOT NULL CHECK (number > 0),
    action     text        NOT NULL,
    characters text[]      NOT NULL DEFAULT '{}',
    speaker    text        NOT NULL DEFAULT '',
    line       text        NOT NULL DEFAULT '',
    emotion    text        NOT NULL DEFAULT '',
    seconds    smallint    NOT NULL CHECK (seconds > 0),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (scene_id, number),
    CHECK ((speaker = '') = (line = ''))
);
