# Модель данных приложения

Используется одна база данных PostgreSQL 16 с двумя схемами: `app` принадлежит backend, `ai` — AI-сервису. Keycloak использует отдельную базу данных того же экземпляра, витрины размещаются в отдельном контейнере DWH (см. [платформу данных](data-platform.md)). Строки результатов запросов в БД приложения не хранятся.

Сущности разделены на три группы, связанные через `app_user` и `db_table`.

## 1. Пользователи, диалоги и запуски

```mermaid
erDiagram
    department ||--o{ app_user : "сотрудники"
    department ||--o{ department : "подчинение"
    app_user ||--o{ chat : "диалоги"
    chat ||--o{ message : "сообщения"
    chat ||--o{ query_run : "запуски"
    message ||--o| query_run : "инициирует"
    query_run ||--o{ run_step : "этапы"
    query_run ||--o{ run_event : "события"
    query_run ||--o{ generated_sql : "варианты SQL"
    query_run ||--o| run_result : "сведения о результате"
    query_run ||--o{ run_table_usage : "использованные таблицы"
    app_user ||--o{ saved_query : "сохранённые запросы"
    query_run |o--o{ saved_query : "источник SQL"
    app_user ||--o{ dashboard : "дашборды"
    dashboard ||--o{ dashboard_widget : "виджеты"
    saved_query ||--o{ dashboard_widget : "данные виджета"

    department {
        varchar code PK
        varchar name
        varchar parent_code FK
    }
    app_user {
        uuid id PK
        uuid keycloak_sub UK
        varchar login UK
        varchar full_name
        varchar department_code FK
        varchar position
        smallint grade
        timestamptz attributes_seen_at
        timestamptz blocked_at
        timestamptz last_login_at
    }
    chat {
        uuid id PK
        uuid user_id FK
        varchar title
        timestamptz created_at
        timestamptz updated_at
    }
    message {
        uuid id PK
        uuid chat_id FK
        varchar role "user или assistant"
        jsonb blocks "text, clarification, interpretation, sql, table_ref, refusal, error"
        uuid run_id FK
        timestamptz created_at
    }
    query_run {
        uuid id PK
        uuid chat_id FK
        uuid user_id FK
        uuid question_message_id FK
        uuid idempotency_key
        varchar request_hash "хэш тела запроса для проверки Idempotency-Key"
        varchar status
        varchar error_code
        varchar decision "generate, clarify, refuse, no_data"
        jsonb interpretation "метрики, измерения, фильтры, период"
        text final_sql
        varchar trino_query_id
        smallint attempts
        smallint clarification_rounds
        bigint access_revision
        varchar lease_owner
        timestamptz lease_until
        timestamptz cancel_requested_at
        varchar llm_model
        int latency_ms
        timestamptz started_at
        timestamptz finished_at
    }
    run_step {
        bigint id PK
        uuid run_id FK
        varchar step "guardrail, retrieval, analyze, generate, validate, execute, verify"
        varchar status
        jsonb payload "без строк результата"
        int duration_ms
        int tokens_in
        int tokens_out
    }
    run_event {
        bigint id PK
        uuid run_id FK
        int seq
        varchar event_type
        jsonb payload
        timestamptz created_at
    }
    generated_sql {
        bigint id PK
        uuid run_id FK
        smallint attempt_no
        text sql_text
        varchar validation_status
        jsonb validation_errors
    }
    run_result {
        uuid run_id PK
        jsonb columns
        int total_rows
        boolean truncated
        jsonb checks "результаты автоматических проверок"
        bigint access_revision
        timestamptz created_at
    }
    run_table_usage {
        uuid run_id PK
        bigint table_id PK
    }
    saved_query {
        uuid id PK
        uuid user_id FK
        uuid source_run_id FK "null после удаления диалога"
        varchar title
        text question
        text sql_text
        jsonb interpretation
        jsonb chart
        timestamptz created_at
        timestamptz updated_at
    }
    dashboard {
        uuid id PK
        uuid user_id FK
        varchar title
        integer version
        timestamptz created_at
        timestamptz updated_at
    }
    dashboard_widget {
        uuid dashboard_id PK
        smallint position PK
        uuid saved_query_id FK
        varchar title
        jsonb chart
        jsonb layout
    }
```

## 2. Каталог метаданных

```mermaid
erDiagram
    data_source ||--o{ db_schema : "схемы"
    db_schema ||--o{ db_table : "таблицы"
    db_table ||--o{ db_column : "колонки"
    data_domain ||--o{ db_table : "таблицы домена"
    data_domain ||--o{ domain_steward : "владельцы"
    db_column ||--o{ table_relation : "исходная колонка"
    db_column ||--o{ table_relation : "целевая колонка"
    glossary_term ||--o{ glossary_link : "связи"
    db_column ||--o{ glossary_link : "термины"
    verified_query ||--o{ verified_query_table : "таблицы"
    db_table ||--o{ verified_query_table : "в проверенных запросах"

    data_source {
        bigint id PK
        varchar name
        varchar kind "postgres, mongodb, s3, dwh"
        varchar trino_catalog UK
        varchar tier "mart, operational"
        boolean user_queryable
        varchar status
        timestamptz last_synced_at
    }
    db_schema {
        bigint id PK
        bigint source_id FK
        varchar name
        text description
    }
    db_table {
        bigint id PK
        bigint schema_id FK
        bigint domain_id FK
        varchar name
        varchar business_name
        text description
        varchar description_source "manual, llm, dbt"
        bigint row_estimate
        boolean hidden
        boolean enabled
    }
    db_column {
        bigint id PK
        bigint table_id FK
        varchar name
        varchar data_type
        boolean is_pk
        text description
        varchar sensitivity "public, internal, confidential, pii"
        boolean dictionary_allowed
        jsonb value_dictionary
        boolean enabled
    }
    table_relation {
        bigint id PK
        bigint from_column_id FK
        bigint to_column_id FK
        varchar cardinality
        varchar origin "declared, inferred, manual"
    }
    data_domain {
        bigint id PK
        varchar name "HR, Finance, Projects"
        varchar owner_department FK
    }
    domain_steward {
        bigint domain_id PK
        uuid user_id PK
    }
    glossary_term {
        bigint id PK
        varchar term
        text synonyms
        text definition
        text sql_expression
    }
    glossary_link {
        bigint term_id PK
        bigint column_id PK
    }
    verified_query {
        bigint id PK
        text question
        text sql_text
        uuid author_id FK
        uuid approved_by FK
        varchar status
    }
    verified_query_table {
        bigint query_id PK
        bigint table_id PK
    }
    metadata_change {
        bigint id PK
        varchar object_type
        bigint object_id
        varchar field
        text old_value
        text new_value
        uuid changed_by FK
        timestamptz changed_at
    }
    metadata_embedding {
        bigint id PK
        varchar object_type "table, column, term, example"
        bigint object_id
        text content
        vector embedding "HNSW, схема ai"
        varchar model
        timestamptz updated_at
    }
```

## 3. Доступ и аудит

```mermaid
erDiagram
    access_policy ||--o{ policy_subject_rule : "условия для субъекта"
    access_policy ||--o{ policy_resource_rule : "объекты"
    db_table ||--o{ policy_resource_rule : "объект"
    app_user ||--o{ access_request : "заявки"
    access_request ||--o| access_grant : "результат согласования"
    app_user ||--o{ access_grant : "разрешения"
    db_table ||--o{ access_grant : "разрешения на таблицу"
    app_user ||--o{ access_revision : "изменения прав"
    app_user ||--o{ audit_event : "действия"

    access_policy {
        bigint id PK
        varchar code UK "P1, P2"
        varchar effect "allow, deny"
        varchar max_sensitivity "public, internal, confidential, pii"
        text row_condition_template "department_code = '{department}'"
        boolean active
        int version
        uuid updated_by FK
        timestamptz updated_at
    }
    policy_subject_rule {
        bigint id PK
        bigint policy_id FK
        varchar attribute "department, position, grade, role"
        varchar operator "eq, in, gte"
        text value
    }
    policy_resource_rule {
        bigint id PK
        bigint policy_id FK
        bigint schema_id FK
        bigint table_id FK
    }
    access_request {
        bigint id PK
        uuid requester_id FK
        bigint table_id FK
        text justification
        varchar status "pending, approved, rejected"
        uuid reviewer_id FK
        text decision_reason
        timestamptz created_at
        timestamptz decided_at
    }
    access_grant {
        bigint id PK
        uuid user_id FK
        bigint table_id FK
        bigint request_id FK
        varchar max_sensitivity "по умолчанию internal"
        uuid granted_by FK
        timestamptz valid_until
        timestamptz revoked_at
    }
    access_revision {
        bigint id PK
        varchar reason "policy, grant, block, sensitivity"
        uuid changed_by FK
        timestamptz changed_at
    }
    audit_event {
        bigint id PK
        timestamptz occurred_at
        uuid actor_id FK
        uuid run_id
        varchar event_type "перечень в схеме AuditEventType"
        varchar outcome "success, denied, failed"
        varchar object_type
        varchar object_id
        varchar trino_query_id
        jsonb details "без строк результата и токенов"
        inet client_ip
    }
```

## Проектные решения

- `app_user` хранит копию профиля из токена. Источником атрибутов для решений о доступе является JWT, а не эта таблица; копия используется для аудита и интерфейса. Пароли не хранятся.
- `app_user.blocked_at` — экстренная блокировка: backend отклоняет запросы заблокированного сотрудника, сотрудник попадает в список блокировок пакета политик.
- `query_run` хранит состояние запуска, аренду (`lease_owner`, `lease_until`), запрос на отмену и ревизию прав, с которой выполнен запуск. Пара (`user_id`, `idempotency_key`) уникальна. В диалоге допускается не более одного незавершённого запуска.
- `query_run.decision` хранит решение AI-сервиса по результату анализа вопроса: `generate`, `clarify`, `refuse` или `no_data`. Повторное выполнение (`POST /runs/{runId}/rerun`) создаёт новый запуск с сохранённым SQL без обращения к языковой модели.
- `audit_event.event_type` принимает значения из схемы `AuditEventType` контракта [backend-api.yaml](../api/backend-api.yaml): `login`, `question_asked`, `sql_executed`, `access_denied`, `export_downloaded`, `policy_changed`, `grant_changed`, `user_blocked`, `metadata_changed`.
- `query_run.request_hash` — хэш тела запроса: повтор с тем же `Idempotency-Key` и другим телом отклоняется с кодом `IDEMPOTENCY_KEY_REUSED`.
- `run_event` — журнал событий SSE для повтора по `Last-Event-ID`.
- `saved_query`, `dashboard` и `dashboard_widget` (расширенный MVP, FR-14) хранят только SQL, интерпретацию и настройки графиков. При открытии дашборда каждый сохранённый запрос выполняется заново с правами просматривающего сотрудника; результаты не сохраняются. `dashboard.version` используется для оптимистической блокировки при изменении.
- `run_result` хранит сведения о результате без строк: колонки, число строк, признак усечения, результаты проверок. Строки находятся только в кэше в памяти backend.
- `message.blocks` содержит типизированные блоки. Блок `table_ref` ссылается на запуск; строки при отображении берутся из кэша или запрашиваются повторно.
- `access_policy` содержит только эффекты `allow` и `deny`; маски и фильтры строк выводятся из `max_sensitivity` и `row_condition_template` по правилам, описанным в документе [Разграничение доступа](access-control.md#семантика-политик).
- `access_revision` увеличивается при любом изменении политик, разрешений, блокировок и уровней конфиденциальности. Максимальное значение — ревизия пакета политик.
- Для `audit_event` пользователю БД разрешены только INSERT и SELECT, в том числе в секциях; таблица секционируется по месяцам. Миграция создаёт секции на 24 месяца вперёд и секцию по умолчанию.
- `db_table.hidden` — сам факт существования таблицы не раскрывается пользователям без доступа.

## Роли PostgreSQL

| Роль | Права | Используется |
|---|---|---|
| `app_owner` | владелец схемы `app`, DDL | Flyway при миграциях |
| `app_rw` | SELECT, INSERT, UPDATE, DELETE в схеме `app`; для `audit_event` только INSERT и SELECT | backend |
| `ai_owner` | владелец схемы `ai`, DDL | миграции AI-сервиса |
| `ai_rw` | SELECT, INSERT, UPDATE, DELETE в схеме `ai` | AI-сервис |
| `keycloak` | владелец базы `keycloak` | Keycloak |
| `backup` | только чтение для резервного копирования | задача резервного копирования |

## Сроки хранения

| Данные | Срок | Механизм |
|---|---|---|
| `chat`, `message`, `query_run` и связанные записи | 90 дней с последней активности | ежесуточная задача очистки |
| Диалог, удалённый сотрудником | сразу | `DELETE /chats/{chatId}` удаляет диалог, сообщения и сведения о запусках; записи `audit_event` сохраняются |
| `run_event` | 7 дней | ежесуточная задача очистки |
| `saved_query`, `dashboard` | до удаления сотрудником | при удалении диалога `source_run_id` обнуляется, сохранённый SQL остаётся |
| `audit_event` | 1 год | удаление секций старше срока |
| Строки результатов | 15 минут | кэш в памяти |

## Индексы

| Таблица | Индекс | Назначение |
|---|---|---|
| `message` | `(chat_id, created_at)` | история диалога |
| `chat` | `(user_id, updated_at DESC)` | список диалогов |
| `query_run` | `(user_id, idempotency_key)`, уникальный | идемпотентность |
| `query_run` | `(status, lease_until)`, частичный, только незавершённые | захват и восстановление |
| `query_run` | `(chat_id)`, уникальный, частичный, только незавершённые | не более одного незавершённого запуска в диалоге |
| `query_run` | `(user_id, started_at DESC)` | история запросов |
| `saved_query` | `(user_id, created_at DESC)` | список сохранённых запросов |
| `dashboard` | `(user_id, updated_at DESC)` | список дашбордов |
| `run_event` | `(run_id, seq)`, уникальный | повтор событий |
| `db_table` | `(schema_id, name)`, уникальный | синхронизация каталога |
| `db_table` | GIN по `to_tsvector(description)` | полнотекстовая часть поиска |
| `metadata_embedding` | HNSW по `embedding` с `vector_cosine_ops` | векторная часть поиска |
| `access_grant` | `(user_id)` с условием `revoked_at IS NULL` | формирование пакета политик |
| `audit_event` | BRIN по `occurred_at` | выборки журнала за период |

## Миграции

- Используется Flyway с миграциями на SQL; файлы размещаются в `backend/src/main/resources/db/migration`. Миграции выполняются ролью `app_owner`, приложение работает под ролью `app_rw`.
- Схемы, роли PostgreSQL и расширение `vector` создаёт скрипт инициализации `deploy/postgres/initdb/01-app.sh`. Таблицы создаются миграциями по областям: `V1` — пользователи и диалоги, `V2` — каталог метаданных, `V3` — запуски, `V4` — доступ, `V5` — аудит, `V6` — сохранённые запросы и дашборды. Последующие миграции содержат по одному логическому изменению.
- Политики P1–P5 демонстрационного стенда загружаются отдельной миграцией.
- Схема воспроизводится в чистом окружении командой `docker compose up`, ручные изменения БД не допускаются.
- Тестовые данные загружаются миграцией в профиле `dev` и не применяются в продуктивном окружении.
