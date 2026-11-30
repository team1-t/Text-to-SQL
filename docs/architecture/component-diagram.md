# Компонентная диаграмма

Диаграмма уровня 2 по модели C4: контейнеры системы и их интеграции. Номер на стрелке соответствует номеру в [реестре интеграций](#реестр-интеграций).

```mermaid
flowchart TB
    emp(["Сотрудник"]):::person
    adm(["Владелец данных,<br/>администратор ИБ"]):::person

    subgraph idn["Аутентификация"]
        ad["AD / LDAP<br/>Каталог пользователей"]:::ext
        kc["Keycloak<br/>OIDC"]:::ext
    end

    subgraph sys["Text-to-SQL"]
        spa["Web-приложение<br/>React, TypeScript"]:::internal
        be["Backend<br/>Java, Spring Boot 3"]:::internal
        ai["AI-сервис<br/>Python, FastAPI"]:::internal
        appdb[("БД приложения<br/>PostgreSQL")]:::store
        vec[("Векторный индекс<br/>pgvector")]:::store
    end

    llm["Языковая модель<br/>OpenAI-совместимый API"]:::ext

    subgraph data["Контур данных"]
        opa["OPA<br/>Политики доступа"]:::enf
        etl["ETL<br/>dbt-trino"]:::internal
        trino["Trino<br/>SQL-движок"]:::enf
        dwh[("DWH<br/>Витрины данных")]:::store
        src[("Системы-источники")]:::ext
    end

    emp -->|"HTTPS"| spa
    adm -->|"HTTPS"| spa
    spa -->|"1 · Вход, OIDC"| kc
    ad -->|"4 · LDAP"| kc
    spa -->|"2 · REST, SSE"| be
    be -->|"3 · Проверка токена"| kc
    be -->|"5 · JDBC"| appdb
    be -->|"6 · REST, сервисный токен"| ai
    ai -->|"7 · HTTPS"| llm
    ai -->|"8 · Поиск"| vec
    be ==>|"9–10 · TLS, от имени сотрудника"| trino
    be -.->|"11 · Пакет политик"| opa
    opa <==>|"12 · Проверка прав"| trino
    trino ==>|"13 · Чтение витрин"| dwh
    etl -->|"15 · TLS, загрузка"| trino
    trino -.->|"14 · Только для ETL"| src

    classDef person fill:#FFFFFF,stroke:#4A5568,stroke-width:1px,color:#1A202C
    classDef internal fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef store fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
    classDef ext fill:#F7FAFC,stroke:#718096,stroke-width:1px,stroke-dasharray:4 3,color:#2D3748
    classDef enf fill:#FFFAF0,stroke:#C05621,stroke-width:2px,color:#7B341E
    style sys fill:none,stroke:#2B6CB0,stroke-width:1px
    style data fill:none,stroke:#C05621,stroke-width:1px,stroke-dasharray:6 4
    style idn fill:none,stroke:#A0AEC0,stroke-dasharray:6 4
```

Интеграции 16 (мониторинг) и 17 (SIEM) на диаграмме не показаны, они приведены в реестре. Сетевое размещение компонентов описано в документе [Развёртывание](deployment.md).

## Ключевые свойства

1. AI-сервис не взаимодействует с Trino и данными: он получает метаданные и возвращает текст SQL-запроса.
2. Доступ к системам-источникам имеет только процесс загрузки (ETL). Пользовательские запросы выполняются только к витринам DWH через каталог, подключённый ролью только на чтение.
3. Каждый пользовательский SQL-запрос выполняется от имени конкретного сотрудника: backend аутентифицируется в Trino по TLS и передаёт JWT сотрудника, а OPA проверяет токен и права.
4. Все внутренние соединения аутентифицированы; перечень приведён в документе [Безопасность](security.md#аутентификация-компонентов).

## Контейнеры

| Контейнер | Технологии | Назначение |
|---|---|---|
| Web-приложение | React, TypeScript, Vite | диалоговый интерфейс, результаты, каталог данных, разделы администрирования |
| Backend | Java, Spring Boot 3 | приём и оркестрация запросов, контроль доступа, проверка и выполнение SQL, метаданные, пакет политик, аудит |
| AI-сервис | Python, FastAPI | входной фильтр, поиск метаданных, формирование и исправление SQL |
| БД приложения | PostgreSQL 16 | состояние приложения, метаданные, политики, аудит; строки результатов не хранятся |
| Векторный индекс | PostgreSQL 16, pgvector | эмбеддинги метаданных и проверенных запросов; схема `ai` того же экземпляра PostgreSQL |
| Keycloak | Keycloak | аутентификация по OIDC, роли и атрибуты в токене |
| Trino | Trino | единый SQL-движок, аутентификация клиентов, применение решений о доступе, ограничение ресурсов |
| OPA | Open Policy Agent | проверка JWT и принятие решений по политикам доступа |
| DWH | PostgreSQL на стенде | витрины hr, projects, finance, common |
| ETL | dbt-trino | загрузка витрин по расписанию |
| Языковая модель | внешний сервис на тестовых данных, в дальнейшем локальная модель | формирование SQL и эмбеддингов через OpenAI-совместимый API |

## Реестр интеграций

| № | Откуда → куда | Протокол и аутентификация | Передаваемые данные | Уровень |
|---|---|---|---|---|
| 1 | Браузер → Keycloak | OIDC Authorization Code + PKCE | вход пользователя, access- и refresh-токены | Core |
| 2 | Web-приложение → Backend | HTTPS, REST/JSON и SSE, токен Bearer с `aud = text2sql-api` | вопросы, уточнения, этапы обработки, результат | Core |
| 3 | Backend → Keycloak | JWKS по HTTPS | открытые ключи для проверки подписи токена | Core |
| 4 | AD / LDAP → Keycloak | LDAP User Federation | учётные записи и атрибуты сотрудников | Prod; на стенде — импорт realm |
| 5 | Backend → БД приложения | JDBC, роль `app_rw`; миграции — роль `app_owner` | диалоги, запуски, события, метаданные, политики, аудит | Core |
| 6 | Backend → AI-сервис | REST/JSON по OpenAPI, сервисный токен | вопрос, история без строк результата, область доступа → решение и SQL | Core |
| 7 | AI-сервис → языковая модель | HTTPS, OpenAI-совместимый API, ключ API | контекст с метаданными, запросы эмбеддингов | Core |
| 8 | AI-сервис → векторный индекс | PostgreSQL, роль `ai_rw`, схема `ai` | поиск метаданных и проверенных запросов | Core |
| 9 | Backend → Trino | HTTPS, JDBC: `user = svc-text2sql` с паролем, `sessionUser` = сотрудник, `extraCredentials` = JWT сотрудника | SQL, EXPLAIN, отмена запроса | Core |
| 10 | Backend → Trino | HTTPS, JDBC от имени `svc-text2sql` | чтение метаданных каталога `dwh` для синхронизации | Core |
| 11 | Backend → OPA | OPA Bundle API: OPA запрашивает пакет каждые 10–30 с с токеном Bearer | политики, временные разрешения, уровни конфиденциальности, JWKS, блокировки, ревизия | Core |
| 12 | Trino → OPA | OPA-плагин Trino | запросы решений, фильтры строк, маски колонок | Core |
| 13 | Trino → DWH | коннектор PostgreSQL: каталог `dwh` (роль `dwh_reader`) и каталог `dwh_write` (роль `dwh_writer`) | чтение витрин; запись только при загрузке | Core |
| 14 | Trino → системы-источники | коннекторы PostgreSQL и MongoDB с ролями только на чтение; Hive/S3 | чтение только для пользователя `etl` | Core: PostgreSQL и MongoDB; Ext: S3 |
| 15 | ETL → Trino | HTTPS, `user = etl` с паролем | `INSERT … SELECT` в каталог `dwh_write` | Core |
| 16 | Все компоненты → мониторинг | Prometheus, OTLP, журналы | метрики, трассировки, журналы | Ext |
| 17 | Аудит и OPA → SIEM | syslog или Kafka | события безопасности, журналы решений | Prod |
