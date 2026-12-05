-- Пользователи и диалоги. Описание модели: docs/architecture/data-model.md.

CREATE TABLE department (
    code        varchar(32) PRIMARY KEY,
    name        varchar(200) NOT NULL,
    parent_code varchar(32) REFERENCES department (code)
);

CREATE TABLE app_user (
    id                 uuid PRIMARY KEY,
    keycloak_sub       uuid         NOT NULL UNIQUE,
    login              varchar(64)  NOT NULL UNIQUE,
    full_name          varchar(200) NOT NULL,
    department_code    varchar(32) REFERENCES department (code),
    position           varchar(64),
    grade              smallint,
    attributes_seen_at timestamptz  NOT NULL,
    blocked_at         timestamptz,
    last_login_at      timestamptz
);

CREATE TABLE chat (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES app_user (id),
    title      varchar(120) NOT NULL,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL
);

CREATE INDEX chat_user_updated_idx ON chat (user_id, updated_at DESC, id DESC);
