CREATE TABLE users (
    id                uuid PRIMARY KEY,
    name              text        NOT NULL,
    role              text        NOT NULL CHECK (role IN ('VIEWER', 'CREATOR', 'ADMIN')),
    password_hash     text        NOT NULL,
    starting_password boolean     NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX users_name ON users (lower(name));

-- Only a hash of the token is kept, so a copy of this table cannot be used to sign in.
CREATE TABLE sessions (
    token_hash text PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL
);
