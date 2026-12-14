# Архитектура backend

Диаграмма уровня 3 по модели C4. Backend реализован как модульный монолит на Spring Boot 3. Модули взаимодействуют через публичные интерфейсы, предметная логика зависит только от портов, а инфраструктура подключается через адаптеры.

```mermaid
flowchart LR
    subgraph inbound["Входящие адаптеры"]
        sec["Spring Security<br/>Проверка JWT"]:::adapter
        guard_in["Фильтр доступа<br/>Блокировка, владелец, лимиты"]:::adapter
        rest["REST API<br/>/api/v1"]:::adapter
        sse["SSE<br/>Поток и повтор событий"]:::adapter
    end

    orch["Оркестратор запроса<br/>Захват, аренда, состояния,<br/>восстановление, отмена"]:::core

    subgraph modules["Модули предметной области"]
        m_chat["chat<br/>Диалоги и сообщения"]:::internal
        m_access["access<br/>Политики, ревизия прав"]:::internal
        m_catalog["catalog<br/>Каталог метаданных"]:::internal
        m_guard["sqlguard<br/>Проверка SQL"]:::internal
        m_exec["execution<br/>Выполнение и проверка<br/>результата"]:::internal
        m_audit["audit<br/>Журнал аудита"]:::internal
    end

    subgraph outbound["Исходящие адаптеры"]
        a_ai["Клиент AI-сервиса"]:::adapter
        a_opa["Пакет политик OPA<br/>внутренний порт"]:::adapter
        a_meta["Метаданные Trino"]:::adapter
        a_parser["trino-parser"]:::adapter
        a_jdbc["Trino JDBC<br/>sessionUser, JWT"]:::adapter
        a_cache["Кэш результатов<br/>в памяти, 15 минут"]:::adapter
        a_pg[("PostgreSQL<br/>JPA-репозитории")]:::store
    end

    sec --> guard_in
    guard_in --> rest
    rest -->|"Команды"| orch
    sse -->|"Подписка"| orch
    orch --> modules
    orch -->|"LlmPort"| a_ai
    m_access --> a_opa
    m_catalog --> a_meta
    m_guard --> a_parser
    m_guard -->|"EXPLAIN"| a_jdbc
    m_exec --> a_jdbc
    m_exec --> a_cache
    modules -->|"Хранение"| a_pg

    classDef core fill:#2B6CB0,stroke:#1A4971,stroke-width:2px,color:#FFFFFF
    classDef internal fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef adapter fill:#FFFFFF,stroke:#4A5568,stroke-width:1px,color:#1A202C
    classDef store fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
    style inbound fill:none,stroke:#A0AEC0,stroke-dasharray:6 4
    style modules fill:none,stroke:#2B6CB0
    style outbound fill:none,stroke:#A0AEC0,stroke-dasharray:6 4
```

Порядок шагов обработки вопроса известен только оркестратору. Модули не вызывают друг друга напрямую.

## Модули

| Модуль | Назначение | Таблицы |
|---|---|---|
| `identity` | преобразование JWT в текущего пользователя, проверка блокировки, обновление профиля | `app_user`, `department` |
| `chat` | диалоги, сообщения, проверка владельца, журнал событий и повтор по `Last-Event-ID`; сохранённые запросы и дашборды (Ext) | `chat`, `message`, `run_event`, `saved_query`, `dashboard`, `dashboard_widget` |
| `orchestrator` | приём запуска с `Idempotency-Key`, захват с арендой, машина состояний, тайм-ауты, исправление SQL, отмена, восстановление | `query_run`, `run_step`, `generated_sql` |
| `catalog` | источники, таблицы, колонки, связи, уровни конфиденциальности, глоссарий, проверенные запросы | `data_source` … `verified_query` |
| `access` | политики ABAC, временные разрешения, заявки, область доступа, ревизия прав, пакет политик для OPA, экстренная блокировка | `access_policy`, `policy_*`, `access_grant`, `access_request`, `access_revision` |
| `sqlguard` | синтаксический анализ SQL парсером Trino, правила, ограничение строк, `EXPLAIN (TYPE VALIDATE)` | — |
| `execution` | выполнение от имени сотрудника, кэш результатов, автоматические проверки, выгрузка в Excel повторным выполнением | `run_result` |
| `audit` | неизменяемый журнал событий, аналитика использования (Ext) | `audit_event` |

## Структура пакетов

```text
ru.team1.text2sql
├── identity
├── chat
├── orchestrator
├── catalog
├── access
├── sqlguard
├── execution
├── audit
└── shared        ← порты, ошибки, общие типы
```

Каждый модуль содержит пакеты `api` (публичный интерфейс и DTO), `domain` (предметная логика) и `infra` (адаптеры: JPA, клиенты Trino, OPA и AI-сервиса). Другие модули используют только `api` (`@NamedInterface`). Соблюдение правила проверяется в CI тестом Spring Modulith (`ModularityTest`).

Интерфейсы контроллеров и DTO генерируются при сборке из [backend-api.yaml](../api/backend-api.yaml) в пакет `ru.team1.contract.backend` (каталог `build/generated`, в репозиторий не попадает). Контроллеры модулей реализуют эти интерфейсы; операция без реализации возвращает 501. Тест `ContractCoverageTest` проверяет, что у каждой операции контракта есть обработчик, а конфигурация безопасности запрещает пути `/admin/**`, для которых не задана роль. Swagger UI (`/swagger-ui.html`) показывает сам контракт, а не описание, построенное по коду.

## Порты

| Порт | Назначение | Реализация |
|---|---|---|
| `LlmPort` | анализ вопроса, формирование и исправление SQL | REST-клиент AI-сервиса с сервисным токеном |
| `QueryEnginePort` | EXPLAIN, выполнение, отмена, чтение метаданных | Trino JDBC по TLS |
| `PolicyBundlePort` | формирование пакета политик | эндпоинт `/internal/opa/bundle.tar.gz` на внутреннем порту |
| `ResultCachePort` | временное хранение строк результата | кэш Caffeine в памяти; в целевой архитектуре — распределённый зашифрованный кэш |
| Репозитории | хранение | Spring Data JPA |

В тестах порты заменяются тестовыми реализациями, что позволяет проверять логику оркестратора без Trino и языковой модели.

## Фоновые задачи

| Задача | Периодичность | Назначение |
|---|---|---|
| Восстановление запусков | каждые 30 секунд | перевод запусков с истёкшей арендой в FAILED и отмена запросов в Trino |
| Истечение ожидания уточнения | каждую минуту | перевод запусков в EXPIRED через 30 минут ожидания |
| Синхронизация каталога | ежесуточно после загрузки и по запросу | чтение метаданных Trino и описаний dbt |
| Очистка по срокам хранения | ежесуточно | удаление диалогов старше 90 дней и событий старше 7 дней |

## Размещение логики, валидации и хранения

| Аспект | Размещение |
|---|---|
| Бизнес-логика | оркестратор и модули backend; подготовка контекста и поиск метаданных — в AI-сервисе |
| Аутентификация и владелец ресурса | Spring Security и фильтр доступа до вызова контроллера |
| Валидация входных данных | Spring Validation для DTO: длина вопроса до 2 000 символов, ответа на уточнение — до 500 |
| Валидация SQL | модуль `sqlguard` до выполнения; Trino и OPA во время выполнения |
| Проверка вопроса | входной фильтр в AI-сервисе; мера контроля качества, а не граница безопасности |
| Хранение | PostgreSQL: состояние, метаданные, политики, аудит; схема `ai`: векторный индекс; DWH: бизнес-данные; строки результатов — только в памяти |

## Формат ошибок

Используется формат Problem Details (RFC 9457, `application/problem+json`), который поддерживается Spring Boot 3.

```json
{
  "type": "/errors/access-denied",
  "title": "Нет доступа к данным",
  "status": 403,
  "detail": "Нет доступа к таблице finance.fact_expense",
  "code": "ACCESS_DENIED",
  "runId": "5f0c2a1e-…",
  "canRequestAccess": true
}
```

## Технологии

| Задача | Решение |
|---|---|
| Язык и фреймворк | Java 21 при согласовании, иначе Java 17; Spring Boot 3 |
| Контроль границ модулей | Spring Modulith или ArchUnit |
| Безопасность | spring-boot-starter-oauth2-resource-server |
| Ограничение частоты | Bucket4j |
| Отказоустойчивость | Resilience4j: тайм-ауты, circuit breaker |
| Кэш результатов | Caffeine |
| Миграции | Flyway |
| Trino | trino-jdbc и trino-parser той же версии, что и сервер |
| Выгрузка в Excel | Apache POI SXSSF, потоковая запись без временных файлов |
| Тестирование | JUnit 5, Mockito, Testcontainers с PostgreSQL и Trino |
