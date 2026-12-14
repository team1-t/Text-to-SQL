-- Каталог метаданных.

CREATE TABLE data_source (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name           varchar(100) NOT NULL,
    kind           varchar(16)  NOT NULL CHECK (kind IN ('postgres', 'mongodb', 's3', 'dwh')),
    trino_catalog  varchar(64)  NOT NULL UNIQUE,
    tier           varchar(16)  NOT NULL CHECK (tier IN ('mart', 'operational')),
    user_queryable boolean      NOT NULL DEFAULT false,
    status         varchar(16)  NOT NULL DEFAULT 'active',
    last_synced_at timestamptz
);

CREATE TABLE db_schema (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id   bigint      NOT NULL REFERENCES data_source (id),
    name        varchar(64) NOT NULL,
    description text,
    UNIQUE (source_id, name)
);

CREATE TABLE data_domain (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name             varchar(64) NOT NULL UNIQUE,
    owner_department varchar(32) REFERENCES department (code)
);

CREATE TABLE db_table (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    schema_id          bigint       NOT NULL REFERENCES db_schema (id),
    domain_id          bigint REFERENCES data_domain (id),
    name               varchar(128) NOT NULL,
    business_name      varchar(200),
    description        text,
    description_source varchar(16) CHECK (description_source IN ('manual', 'llm', 'dbt')),
    row_estimate       bigint,
    hidden             boolean      NOT NULL DEFAULT false,
    enabled            boolean      NOT NULL DEFAULT true,
    UNIQUE (schema_id, name)
);

CREATE INDEX db_table_description_fts_idx
    ON db_table USING gin (to_tsvector('russian', coalesce(description, '')));

CREATE TABLE db_column (
    id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    table_id           bigint       NOT NULL REFERENCES db_table (id) ON DELETE CASCADE,
    name               varchar(128) NOT NULL,
    data_type          varchar(64)  NOT NULL,
    is_pk              boolean      NOT NULL DEFAULT false,
    description        text,
    sensitivity        varchar(16)  NOT NULL DEFAULT 'internal'
        CHECK (sensitivity IN ('public', 'internal', 'confidential', 'pii')),
    dictionary_allowed boolean      NOT NULL DEFAULT false,
    value_dictionary   jsonb,
    enabled            boolean      NOT NULL DEFAULT true,
    UNIQUE (table_id, name)
);

CREATE TABLE table_relation (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_column_id bigint      NOT NULL REFERENCES db_column (id) ON DELETE CASCADE,
    to_column_id   bigint      NOT NULL REFERENCES db_column (id) ON DELETE CASCADE,
    cardinality    varchar(16) NOT NULL,
    origin         varchar(16) NOT NULL CHECK (origin IN ('declared', 'inferred', 'manual'))
);

CREATE TABLE domain_steward (
    domain_id bigint NOT NULL REFERENCES data_domain (id) ON DELETE CASCADE,
    user_id   uuid   NOT NULL REFERENCES app_user (id),
    PRIMARY KEY (domain_id, user_id)
);

CREATE TABLE glossary_term (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    term           varchar(200) NOT NULL UNIQUE,
    synonyms       text,
    definition     text,
    sql_expression text
);

CREATE TABLE glossary_link (
    term_id   bigint NOT NULL REFERENCES glossary_term (id) ON DELETE CASCADE,
    column_id bigint NOT NULL REFERENCES db_column (id) ON DELETE CASCADE,
    PRIMARY KEY (term_id, column_id)
);

CREATE TABLE verified_query (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    question    text        NOT NULL,
    sql_text    text        NOT NULL,
    author_id   uuid REFERENCES app_user (id),
    approved_by uuid REFERENCES app_user (id),
    status      varchar(16) NOT NULL
);

CREATE TABLE verified_query_table (
    query_id bigint NOT NULL REFERENCES verified_query (id) ON DELETE CASCADE,
    table_id bigint NOT NULL REFERENCES db_table (id),
    PRIMARY KEY (query_id, table_id)
);

CREATE TABLE metadata_change (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    object_type varchar(16) NOT NULL,
    object_id   bigint      NOT NULL,
    field       varchar(64) NOT NULL,
    old_value   text,
    new_value   text,
    changed_by  uuid REFERENCES app_user (id),
    changed_at  timestamptz NOT NULL DEFAULT now()
);
