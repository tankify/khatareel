CREATE TABLE assets (
    id         uuid PRIMARY KEY,
    story_id   uuid        NOT NULL REFERENCES stories (id),
    type       text        NOT NULL CHECK (type IN ('CHARACTER', 'PLACE', 'PROP')),
    name       text        NOT NULL,
    aliases    text[]      NOT NULL,
    position   smallint    NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX assets_of_story ON assets (story_id);

-- A locked version never changes. Editing it adds the next number.
CREATE TABLE asset_versions (
    id         uuid PRIMARY KEY,
    asset_id   uuid        NOT NULL REFERENCES assets (id) ON DELETE CASCADE,
    number     smallint    NOT NULL CHECK (number > 0),
    label      text        NOT NULL,
    look       text        NOT NULL,
    picture    text        NOT NULL DEFAULT '',
    locked     boolean     NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE (asset_id, number),
    CHECK (NOT locked OR picture <> '')
);
