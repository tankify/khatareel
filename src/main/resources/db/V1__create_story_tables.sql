CREATE TABLE ideas (
    id         uuid PRIMARY KEY,
    text       varchar(500) NOT NULL,
    created_at timestamptz  NOT NULL DEFAULT now()
);

-- One run of StoryWriter and StoryJudge for an idea.
CREATE TABLE story_batches (
    id                uuid PRIMARY KEY,
    idea_id           uuid        NOT NULL REFERENCES ideas (id),
    selected_story_id uuid,
    created_at        timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE stories (
    id       uuid PRIMARY KEY,
    batch_id uuid     NOT NULL REFERENCES story_batches (id),
    position smallint NOT NULL,
    title    text     NOT NULL,
    logline  text     NOT NULL,
    body     text     NOT NULL,
    hook     smallint NOT NULL CHECK (hook BETWEEN 1 AND 10),
    arc      smallint NOT NULL CHECK (arc BETWEEN 1 AND 10),
    idea_fit smallint NOT NULL CHECK (idea_fit BETWEEN 1 AND 10),
    safe     boolean  NOT NULL,
    reason   text,
    UNIQUE (batch_id, position),
    UNIQUE (batch_id, id)
);

-- A batch can only pick one of its own stories.
ALTER TABLE story_batches
    ADD FOREIGN KEY (id, selected_story_id) REFERENCES stories (batch_id, id);

CREATE INDEX story_batches_newest_first ON story_batches (created_at DESC);
