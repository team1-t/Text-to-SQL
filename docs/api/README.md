# API

Контракты разрабатываются до реализации (contract-first, [ADR-0012](../adr/0012-contract-first.md)): по ним frontend, backend и AI-сервис работают параллельно.

| Файл | Контракт | Стиль полей | Статус |
|---|---|---|---|
| [`backend-api.yaml`](backend-api.yaml) | Web-приложение ↔ Backend | camelCase | черновик 0.1.0 |
| [`ai-service-api.yaml`](ai-service-api.yaml) | Backend ↔ AI-сервис | snake_case | черновик 0.1.0 |
| [`redocly.yaml`](redocly.yaml) | конфигурация линтера | — | — |

Формат — OpenAPI 3.1. Стиль полей выбран по языку основного потребителя: camelCase для Java и TypeScript, snake_case для Python. Backend настраивает для клиента AI-сервиса стратегию именования Jackson `SNAKE_CASE`.

## Фиксация и изменения

1. Черновик проходит ревью в Pull Request: frontend проверяет публичный API, AI/ML — внутренний.
2. После слияния в `develop` версия меняется на `1.0.0`, контракт считается зафиксированным.
3. Любое изменение — отдельный Pull Request с согласия всех потребителей контракта. Совместимые изменения (новое необязательное поле, новая операция) увеличивают минорную версию, несовместимые — мажорную.

## Общие правила

| Правило | Описание |
|---|---|
| Версионирование | префикс `/api/v1` для публичного API, `/v1` для AI-сервиса |
| Аутентификация | токен Keycloak Bearer с `aud = text2sql-api`; для AI-сервиса — сервисный токен |
| Проверка владельца | каждая операция над диалогом, запуском, результатом и событиями проверяет, что ресурс принадлежит текущему пользователю; для чужого ресурса возвращается 404 |
| Порядок проверок | аутентификация → блокировка → владелец ресурса → ограничение частоты → валидация → постановка в обработку |
| Идемпотентность | операции создания запусков требуют заголовок `Idempotency-Key` (UUID); повтор с другим телом — 422 `IDEMPOTENCY_KEY_REUSED` |
| Ограничение частоты | превышение возвращает 429 с заголовком `Retry-After` |
| Ошибки | Problem Details (RFC 9457) с полем `code`; перечень кодов — схема `ErrorCode` |
| Валидация | вопрос — до 2 000 символов, ответ на уточнение — до 500 |
| События | SSE с полем `id` и поддержкой `Last-Event-ID`; события перечислены в `x-sse-events` |
| Пагинация | списки — курсором (`limit`, `cursor`, `nextCursor`); строки результата — `offset` и `limit` до 500 |
| Журналы | токены, строки результатов и тексты вопросов не записываются в журналы приложения |

## Публичный API

Операции сгруппированы так же, как в Swagger UI. Колонка «Требование» связывает операцию с [функциональными требованиями](../requirements/functional.md).

| Группа | Операция | Назначение | Роль | Требование | Уровень |
|---|---|---|---|---|---|
| `me` | `GET /me` | профиль и роли текущего пользователя | сотрудник | FR-01, FR-09 | Core |
| `chats` | `GET`, `POST /chats` | список своих диалогов, создание диалога | сотрудник | FR-02 | Core |
| `chats` | `GET`, `PATCH`, `DELETE /chats/{chatId}` | диалог, переименование, удаление | владелец | FR-02 | Core |
| `chats` | `GET /chats/{chatId}/messages` | история диалога без строк результатов | владелец | FR-02, FR-08 | Core |
| `chats` | `POST /chats/{chatId}/messages` | задать вопрос; ответ `202` с `runId` | владелец | FR-02 | Core |
| `runs` | `GET /runs/{runId}` | состояние запуска, интерпретация, объяснение и SQL | владелец | FR-08, FR-18 | Core |
| `runs` | `GET /runs/{runId}/events` | поток событий SSE | владелец | FR-08 | Core |
| `runs` | `POST /runs/{runId}/clarification` | ответ на уточняющий вопрос: вариант или свой текст | владелец | FR-07 | Core |
| `runs` | `POST /runs/{runId}/cancel` | отмена обработки | владелец | FR-24 | Core |
| `runs` | `POST /runs/{runId}/rerun` | повторное выполнение сохранённого SQL с текущими правами | владелец | FR-24 | Core |
| `runs` | `POST /runs/{runId}/refine` | изменение параметров интерпретации и повторный запуск | владелец | FR-08 | Ext |
| `runs` | `GET /runs/{runId}/result` | строки из кэша; после истечения — 409 `RESULT_EXPIRED` | владелец | FR-08, FR-12 | Core |
| `runs` | `GET /runs/{runId}/export.xlsx` | выгрузка в Excel повторным выполнением | владелец | FR-12 | Core |
| `saved-queries` | `GET`, `POST /saved-queries`; `GET`, `PATCH`, `DELETE /saved-queries/{id}` | сохранённые запросы: SQL и настройки графика без строк | владелец | FR-14, FR-15 | Ext |
| `saved-queries` | `POST /saved-queries/{id}/execute` | выполнение сохранённого SQL с правами текущего сотрудника | владелец | FR-14 | Ext |
| `dashboards` | `GET`, `POST /dashboards`; `GET`, `PUT`, `DELETE /dashboards/{id}` | дашборды из сохранённых запросов | владелец | FR-14 | Ext |
| `catalog` | `GET /catalog/domains`, `/catalog/tables`, `/catalog/tables/{tableId}` | домены и доступные таблицы | сотрудник | FR-13 | Ext |
| `access` | `GET`, `POST /access-requests` | заявки на доступ | сотрудник | FR-23 | Ext |
| `access` | `POST /access-requests/{id}/approve`, `/reject` | решение по заявке | владелец данных домена | FR-23 | Ext |
| `access` | `GET /access-grants`, `DELETE /access-grants/{id}` | временные разрешения и их отзыв | сотрудник; отзыв — владелец данных или администратор ИБ | FR-23, NFR-12 | Ext |
| `admin-users` | `GET /admin/users` | сотрудники, фильтр заблокированных | администратор ИБ | FR-25 | Core |
| `admin-users` | `POST`, `DELETE /admin/users/{login}/block` | экстренная блокировка и её снятие | администратор ИБ | FR-25 | Core |
| `admin-audit` | `GET /admin/audit` | журнал аудита | администратор ИБ | FR-19 | Core |
| `admin-audit` | `GET /admin/analytics/usage` | доля успешных ответов, отказы, время обработки, востребованные таблицы | администратор ИБ | FR-21 | Ext |
| `admin-sources` | `GET /admin/data-sources`, `/admin/data-sources/{id}`; `POST /admin/data-sources/{id}/sync` | структура подключённых источников, синхронизация каталога | администратор ИБ | FR-16 | Ext |
| `admin-sources` | `GET /admin/domains`, `PUT /admin/domains/{id}/stewards` | домены и назначение владельцев данных | администратор ИБ | FR-17, FR-23 | Ext |
| `admin-metadata` | `GET /admin/tables`, `GET`, `PATCH /admin/tables/{id}`, `PATCH /admin/columns/{id}` | описания и уровни конфиденциальности, включая скрытые таблицы | владелец данных домена | FR-17 | Ext |
| `admin-metadata` | `GET`, `POST /admin/glossary`; `PUT`, `DELETE /admin/glossary/{id}` | глоссарий терминов для AI-пайплайна | владелец данных | FR-04, FR-05 | Ext |
| `admin-verified-queries` | `GET`, `POST /admin/verified-queries`; `GET`, `PUT`, `DELETE /admin/verified-queries/{id}` | библиотека проверенных запросов | владелец данных домена | FR-20 | Ext |
| `admin-policies` | `GET`, `POST /admin/policies`; `PUT`, `DELETE /admin/policies/{id}` | политики доступа | администратор ИБ | FR-22 | Ext |

Требования без собственных операций: FR-03–FR-06, FR-10 выполняются внутри обработки запуска и AI-сервиса, FR-11 — процессом загрузки, FR-15 — на клиенте по строкам результата.

Пути указаны относительно `/api/v1`.

## Внутренние интерфейсы

| Операция | Назначение | Доступ |
|---|---|---|
| `POST /v1/analyze` | входной фильтр, поиск метаданных, решение, интерпретация, уточнение | backend, сервисный токен |
| `POST /v1/generate` | SQL, объяснение, самопроверка | backend, сервисный токен |
| `POST /v1/repair` | исправление SQL по очищенному описанию ошибки | backend, сервисный токен |
| `POST /v1/index` | обновление векторного индекса | backend, сервисный токен |
| `GET /v1/health` | проверка готовности | без аутентификации |
| `GET /internal/opa/bundle.tar.gz` | пакет политик с поддержкой ETag | OPA, токен Bearer; внутренний порт backend; в контракт Web-приложения не входит |

## Swagger UI

| Сервис | Адрес | Авторизация |
|---|---|---|
| Backend | `http://127.0.0.1:8000/swagger-ui.html` — показывает `backend-api.yaml`; группы свёрнуты, доступен поиск по группам и ссылки на операции | кнопка Authorize, токен из `scripts/dev-token.sh [логин]` |
| AI-сервис | `http://127.0.0.1:8001/v1/docs` — описание, построенное FastAPI; соответствие контракту проверяет тест `test_contract.py` | сервисный токен `AI_SERVICE_TOKEN` из `.env` |

Запуск локального окружения описан в [README.md](../../README.md) в корне репозитория.

## Инструменты

Проверка спецификаций (выполняется и в CI):

```bash
npx @redocly/cli@2.82.0 lint --config docs/api/redocly.yaml
```

Просмотр документации в браузере:

```bash
npx @redocly/cli@2.82.0 preview-docs docs/api/backend-api.yaml
```

Заглушка backend для frontend. Prism отвечает примерами и проверяет запросы по контракту (токен, `Idempotency-Key`, ограничения полей). Пути обслуживаются без префикса `/api/v1`, поэтому в режиме заглушки базовый адрес клиента — `http://127.0.0.1:4010`. Поток SSE заглушка не воспроизводит; для него используется отдельный тестовый скрипт.

```bash
npx @stoplight/prism-cli@5.16.0 mock docs/api/backend-api.yaml -p 4010
```

Заглушка AI-сервиса для backend:

```bash
npx @stoplight/prism-cli@5.16.0 mock docs/api/ai-service-api.yaml -p 4011
```

Генерация кода из контрактов:

| Потребитель | Инструмент | Что генерируется |
|---|---|---|
| Backend | openapi-generator, генератор `spring` с `interfaceOnly=true`, `useSpringBoot3=true` | интерфейсы контроллеров и DTO; контроллеры реализуют интерфейсы, расхождение с контрактом не компилируется |
| Backend, клиент AI-сервиса | openapi-generator, генератор `java` с библиотекой `restclient` | клиент и DTO |
| Frontend (Angular) | openapi-generator, генератор `typescript-angular` | сервисы и модели TypeScript |
| AI-сервис | datamodel-code-generator, настройки в `ai-service/pyproject.toml` | модели Pydantic в `contract/models.py`; CI проверяет, что файл соответствует контракту, а тест сравнивает маршруты FastAPI с `ai-service-api.yaml` |
