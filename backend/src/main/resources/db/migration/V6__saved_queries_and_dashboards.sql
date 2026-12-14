-- Сохранённые запросы и дашборды (FR-14, расширенный MVP). Описание модели: docs/architecture/data-model.md.
-- Хранятся только SQL и настройки графиков; строки результатов не сохраняются (ADR-0011).

CREATE TABLE saved_query (
    id             uuid PRIMARY KEY,
    user_id        uuid         NOT NULL REFERENCES app_user (id),
    source_run_id  uuid REFERENCES query_run (id) ON DELETE SET NULL,
    title          varchar(120) NOT NULL,
    question       text         NOT NULL,
    sql_text       text         NOT NULL,
    interpretation jsonb,
    chart          jsonb,
    created_at     timestamptz  NOT NULL,
    updated_at     timestamptz  NOT NULL
);

CREATE INDEX saved_query_user_created_idx ON saved_query (user_id, created_at DESC, id DESC);

CREATE TABLE dashboard (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES app_user (id),
    title      varchar(120) NOT NULL,
    version    integer      NOT NULL DEFAULT 1,
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL
);

CREATE INDEX dashboard_user_updated_idx ON dashboard (user_id, updated_at DESC);

CREATE TABLE dashboard_widget (
    dashboard_id   uuid     NOT NULL REFERENCES dashboard (id) ON DELETE CASCADE,
    position       smallint NOT NULL,
    saved_query_id uuid     NOT NULL REFERENCES saved_query (id) ON DELETE CASCADE,
    title          varchar(120),
    chart          jsonb,
    layout         jsonb    NOT NULL,
    PRIMARY KEY (dashboard_id, position)
);

CREATE INDEX dashboard_widget_query_idx ON dashboard_widget (saved_query_id);
