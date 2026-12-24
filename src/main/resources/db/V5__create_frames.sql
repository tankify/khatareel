-- The picture of a shot. A rewritten screenplay has new shots, so old pictures go with the old ones.
CREATE TABLE frames (
    shot_id  uuid PRIMARY KEY REFERENCES shots (id) ON DELETE CASCADE,
    picture  text        NOT NULL,
    prompt   text        NOT NULL,
    seed     bigint      NOT NULL,
    drawn_at timestamptz NOT NULL DEFAULT now()
);

-- Which exact version of each asset the picture used.
CREATE TABLE frame_assets (
    shot_id          uuid NOT NULL REFERENCES frames (shot_id) ON DELETE CASCADE,
    asset_version_id uuid NOT NULL REFERENCES asset_versions (id) ON DELETE CASCADE,
    PRIMARY KEY (shot_id, asset_version_id)
);
