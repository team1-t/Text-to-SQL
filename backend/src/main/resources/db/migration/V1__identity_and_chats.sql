CREATE TABLE app.app_user (
    id uuid PRIMARY KEY,
    keycloak_sub uuid NOT NULL UNIQUE,
    login varchar(255) NOT NULL UNIQUE,
    blocked_at timestamp with time zone
);

CREATE TABLE app.chat (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES app.app_user (id),
    title varchar(200) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);

CREATE INDEX chat_owner_updated_idx ON app.chat (user_id, updated_at DESC);

CREATE TABLE app.message (
    id uuid PRIMARY KEY,
    chat_id uuid NOT NULL REFERENCES app.chat (id) ON DELETE CASCADE,
    role varchar(16) NOT NULL CHECK (role IN ('user', 'assistant')),
    blocks jsonb NOT NULL,
    created_at timestamp with time zone NOT NULL
);

CREATE INDEX message_chat_created_idx ON app.message (chat_id, created_at, id);

GRANT SELECT, INSERT, UPDATE ON app.app_user TO app_rw;
GRANT SELECT, INSERT ON app.chat TO app_rw;
GRANT SELECT ON app.message TO app_rw;
