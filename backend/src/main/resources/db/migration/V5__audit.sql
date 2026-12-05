-- Журнал аудита: секционирование по месяцам, приложению разрешены только INSERT и SELECT.

CREATE SEQUENCE audit_event_id_seq AS bigint;

CREATE TABLE audit_event (
    id             bigint      NOT NULL DEFAULT nextval('audit_event_id_seq'),
    occurred_at    timestamptz NOT NULL DEFAULT now(),
    actor_id       uuid REFERENCES app_user (id),
    run_id         uuid,
    event_type     varchar(32) NOT NULL CHECK (event_type IN (
        'login', 'question_asked', 'sql_executed', 'access_denied', 'export_downloaded',
        'policy_changed', 'grant_changed', 'user_blocked', 'metadata_changed')),
    outcome        varchar(16) NOT NULL CHECK (outcome IN ('success', 'denied', 'failed')),
    object_type    varchar(32),
    object_id      varchar(128),
    trino_query_id varchar(64),
    details        jsonb,
    client_ip      inet,
    PRIMARY KEY (id, occurred_at)
) PARTITION BY RANGE (occurred_at);

ALTER SEQUENCE audit_event_id_seq OWNED BY audit_event.id;

CREATE INDEX audit_event_occurred_brin_idx ON audit_event USING brin (occurred_at);

-- Секции на 24 месяца вперёд и секция по умолчанию. Удаление секций старше года и создание новых выполняет
-- задача обслуживания под ролью владельца схемы.
CREATE TABLE audit_event_default PARTITION OF audit_event DEFAULT;

DO $$
DECLARE
    month_start date := date_trunc('month', now())::date;
BEGIN
    FOR i IN 0..23 LOOP
        EXECUTE format(
            'CREATE TABLE audit_event_%s PARTITION OF audit_event FOR VALUES FROM (%L) TO (%L)',
            to_char(month_start + make_interval(months => i), 'YYYY_MM'),
            month_start + make_interval(months => i),
            month_start + make_interval(months => i + 1));
    END LOOP;
END
$$;

-- Права по умолчанию дают роли приложения полный DML; для журнала аудита изменение и удаление запрещены,
-- в том числе в секциях.
DO $$
DECLARE
    part regclass;
BEGIN
    EXECUTE 'REVOKE UPDATE, DELETE, TRUNCATE ON audit_event FROM ${app_rw_role}';
    FOR part IN SELECT inhrelid::regclass FROM pg_inherits WHERE inhparent = 'audit_event'::regclass LOOP
        EXECUTE format('REVOKE UPDATE, DELETE, TRUNCATE ON %s FROM ${app_rw_role}', part);
    END LOOP;
END
$$;
