-- Сообщения, запуски и связанные записи. Строки результатов не хранятся (ADR-0011).

CREATE TABLE message (
    id         uuid PRIMARY KEY,
    chat_id    uuid        NOT NULL REFERENCES chat (id) ON DELETE CASCADE,
    role       varchar(16) NOT NULL CHECK (role IN ('user', 'assistant')),
    blocks     jsonb       NOT NULL,
    run_id     uuid,
    created_at timestamptz NOT NULL
);

CREATE INDEX message_chat_created_idx ON message (chat_id, created_at);

CREATE TABLE query_run (
    id                   uuid PRIMARY KEY,
    chat_id              uuid        NOT NULL REFERENCES chat (id) ON DELETE CASCADE,
    user_id              uuid        NOT NULL REFERENCES app_user (id),
    question_message_id  uuid REFERENCES message (id) ON DELETE SET NULL,
    idempotency_key      uuid        NOT NULL,
    request_hash         varchar(64) NOT NULL,
    status               varchar(32) NOT NULL CHECK (status IN (
        'RECEIVED', 'ANALYZING', 'AWAITING_CLARIFICATION', 'GENERATING', 'VALIDATING', 'EXECUTING', 'VERIFYING',
        'SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED')),
    error_code           varchar(64),
    decision             varchar(16) CHECK (decision IN ('generate', 'clarify', 'refuse', 'no_data')),
    interpretation       jsonb,
    final_sql            text,
    trino_query_id       varchar(64),
    attempts             smallint    NOT NULL DEFAULT 0,
    clarification_rounds smallint    NOT NULL DEFAULT 0,
    access_revision      bigint,
    lease_owner          varchar(128),
    lease_until          timestamptz,
    cancel_requested_at  timestamptz,
    llm_model            varchar(128),
    latency_ms           integer,
    started_at           timestamptz NOT NULL,
    finished_at          timestamptz,
    UNIQUE (user_id, idempotency_key)
);

ALTER TABLE message
    ADD CONSTRAINT message_run_fk FOREIGN KEY (run_id) REFERENCES query_run (id) ON DELETE SET NULL;

-- Захват и восстановление незавершённых запусков.
CREATE INDEX query_run_lease_idx ON query_run (status, lease_until)
    WHERE status NOT IN ('SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED');

-- Не более одного незавершённого запуска в диалоге (409 RUN_IN_PROGRESS).
CREATE UNIQUE INDEX query_run_one_active_per_chat_idx ON query_run (chat_id)
    WHERE status NOT IN ('SUCCEEDED', 'REFUSED', 'FAILED', 'CANCELLED', 'EXPIRED');

CREATE INDEX query_run_user_started_idx ON query_run (user_id, started_at DESC);

CREATE TABLE run_step (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    run_id      uuid        NOT NULL REFERENCES query_run (id) ON DELETE CASCADE,
    step        varchar(16) NOT NULL,
    status      varchar(16) NOT NULL,
    payload     jsonb,
    duration_ms integer,
    tokens_in   integer,
    tokens_out  integer
);

CREATE INDEX run_step_run_idx ON run_step (run_id);

CREATE TABLE run_event (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    run_id     uuid        NOT NULL REFERENCES query_run (id) ON DELETE CASCADE,
    seq        integer     NOT NULL,
    event_type varchar(16) NOT NULL CHECK (event_type IN (
        'stage', 'interpretation', 'clarification', 'result', 'refusal', 'error', 'end')),
    payload    jsonb       NOT NULL,
    created_at timestamptz NOT NULL,
    UNIQUE (run_id, seq)
);

CREATE TABLE generated_sql (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    run_id            uuid        NOT NULL REFERENCES query_run (id) ON DELETE CASCADE,
    attempt_no        smallint    NOT NULL,
    sql_text          text        NOT NULL,
    validation_status varchar(16) NOT NULL,
    validation_errors jsonb
);

CREATE INDEX generated_sql_run_idx ON generated_sql (run_id);

CREATE TABLE run_result (
    run_id          uuid PRIMARY KEY REFERENCES query_run (id) ON DELETE CASCADE,
    columns         jsonb       NOT NULL,
    total_rows      integer     NOT NULL,
    truncated       boolean     NOT NULL,
    checks          jsonb       NOT NULL,
    access_revision bigint      NOT NULL,
    created_at      timestamptz NOT NULL
);

CREATE TABLE run_table_usage (
    run_id   uuid   NOT NULL REFERENCES query_run (id) ON DELETE CASCADE,
    table_id bigint NOT NULL REFERENCES db_table (id),
    PRIMARY KEY (run_id, table_id)
);
