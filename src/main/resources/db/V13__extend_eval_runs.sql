-- Old runs keep working: they count as full runs without the new numbers.
ALTER TABLE eval_runs
    ADD COLUMN size            text NOT NULL DEFAULT 'FULL',
    ADD COLUMN prompts         jsonb NOT NULL DEFAULT '{}',
    ADD COLUMN skipped         smallint NOT NULL DEFAULT 0,
    ADD COLUMN story_score     numeric(4, 1),
    ADD COLUMN listening_score numeric(4, 1);
