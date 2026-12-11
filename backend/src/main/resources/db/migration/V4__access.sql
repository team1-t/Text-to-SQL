-- Политики доступа, временные разрешения, заявки и ревизия прав.

CREATE TABLE access_policy (
    id                     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code                   varchar(32) NOT NULL UNIQUE,
    effect                 varchar(8)  NOT NULL CHECK (effect IN ('allow', 'deny')),
    max_sensitivity        varchar(16) NOT NULL
        CHECK (max_sensitivity IN ('public', 'internal', 'confidential', 'pii')),
    row_condition_template text,
    active                 boolean     NOT NULL DEFAULT true,
    version                integer     NOT NULL DEFAULT 1,
    updated_by             uuid REFERENCES app_user (id),
    updated_at             timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE policy_subject_rule (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    policy_id bigint      NOT NULL REFERENCES access_policy (id) ON DELETE CASCADE,
    attribute varchar(16) NOT NULL CHECK (attribute IN ('department', 'position', 'grade', 'role')),
    operator  varchar(8)  NOT NULL CHECK (operator IN ('eq', 'in', 'gte')),
    value     text        NOT NULL
);

CREATE TABLE policy_resource_rule (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    policy_id bigint NOT NULL REFERENCES access_policy (id) ON DELETE CASCADE,
    schema_id bigint REFERENCES db_schema (id),
    table_id  bigint REFERENCES db_table (id),
    CHECK (num_nonnulls(schema_id, table_id) = 1)
);

CREATE TABLE access_request (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    requester_id    uuid        NOT NULL REFERENCES app_user (id),
    table_id        bigint      NOT NULL REFERENCES db_table (id),
    justification   text        NOT NULL,
    status          varchar(16) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'rejected')),
    reviewer_id     uuid REFERENCES app_user (id),
    decision_reason text,
    created_at      timestamptz NOT NULL DEFAULT now(),
    decided_at      timestamptz
);

CREATE INDEX access_request_requester_idx ON access_request (requester_id, created_at DESC);

CREATE TABLE access_grant (
    id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id         uuid        NOT NULL REFERENCES app_user (id),
    table_id        bigint      NOT NULL REFERENCES db_table (id),
    request_id      bigint REFERENCES access_request (id),
    max_sensitivity varchar(16) NOT NULL DEFAULT 'internal'
        CHECK (max_sensitivity IN ('public', 'internal', 'confidential', 'pii')),
    granted_by      uuid        NOT NULL REFERENCES app_user (id),
    valid_until     timestamptz NOT NULL,
    revoked_at      timestamptz
);

CREATE INDEX access_grant_active_user_idx ON access_grant (user_id) WHERE revoked_at IS NULL;

CREATE TABLE access_revision (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reason     varchar(16) NOT NULL CHECK (reason IN ('policy', 'grant', 'block', 'sensitivity')),
    changed_by uuid REFERENCES app_user (id),
    changed_at timestamptz NOT NULL DEFAULT now()
);
