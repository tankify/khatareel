-- Whose idea this is. Everything made from an idea belongs to the same person.
-- Ideas from before accounts existed have no owner here; the app gives them to Chirag when it starts.
ALTER TABLE ideas ADD COLUMN owner_id uuid REFERENCES users (id);

CREATE INDEX ideas_of_owner ON ideas (owner_id);

-- For finding the owner of a file from its name.
CREATE INDEX asset_versions_by_picture ON asset_versions (picture);
CREATE INDEX frames_by_picture ON frames (picture);
CREATE INDEX recordings_by_audio ON recordings (audio);
CREATE INDEX videos_by_file ON videos (file);
