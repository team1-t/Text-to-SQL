# Text-to-SQL

Внутренний сервис, который отвечает на вопросы сотрудников на естественном языке: формирует SQL для Trino, проверяет его и выполняет с правами сотрудника. Документация — [docs/README.md](docs/README.md).

## Структура проекта

| Каталог | Содержание |
|---|---|
| `backend/` | Spring Boot 3, модульный монолит; интерфейсы контроллеров генерируются из контракта |
| `ai-service/` | FastAPI; модели Pydantic генерируются из контракта |
| `frontend/` | Angular |
| `docs/` | требования, архитектура, ADR, контракты API (`docs/api/`) |
| `deploy/` | конфигурация локального окружения: инициализация PostgreSQL, витрины DWH, Trino, realm Keycloak |
| `scripts/` | вспомогательные скрипты |
| `compose.yaml` | локальная инфраструктура: PostgreSQL, DWH, Trino и Keycloak |

## Требования

- JDK 21 (байт-код backend совместим с Java 17)
- [uv](https://docs.astral.sh/uv/) — Python 3.12 устанавливается автоматически
- Node.js 22
- Docker с Docker Compose

## Локальный запуск

1. Настройки и инфраструктура:

   ```bash
   cp .env.example .env
   ```

   ```bash
   docker compose up -d --build --wait
   ```

   Если `.env` создан раньше, добавьте в него параметры `DWH_*` и `TRINO_*` из `.env.example`.

   Keycloak импортирует realm только при первом запуске. Если у вас уже есть окружение без двухфакторного входа, остановите его командой `docker compose stop` и запустите вместо команды выше `docker compose -p text2sql-auth up -d --build --wait`. Отдельный проект создаст чистые тома для Keycloak и обеих БД, сохранив прежние данные. Для управления этим окружением используйте тот же флаг `-p text2sql-auth`.

2. Backend — миграции Flyway применяются при старте:

   ```bash
   cd backend && ./gradlew bootRun
   ```

3. AI-сервис:

   ```bash
   cd ai-service && uv sync && uv run uvicorn --app-dir src text2sql_ai.main:app --port 8001
   ```

4. Swagger UI: откройте `http://127.0.0.1:8000/swagger-ui.html`, нажмите Authorize и вставьте токен тестового пользователя:

   ```bash
   scripts/dev-token.sh devhead
   ```

   Пользователи realm: `hrbp`, `devhead`, `developer`, `analyst`, `steward` (роль `data_steward`), `secadmin` (роль `security_admin`). Пароль — `DEV_USER_PASSWORD` в `.env`. Токен действует 5 минут.

5. [Фронтенд](frontend/README.md) и вход через Keycloak

   ```bash
   cd frontend && npm ci && npm start
   ```

   Откройте `http://127.0.0.1:5173/`. При первом входе привяжите приложение-аутентификатор по QR-коду и введите шестизначный код. Для `scripts/dev-token.sh` используйте отдельного тестового пользователя без привязанного TOTP.

## Порты

| Сервис | Адрес |
|---|---|
| Backend | `127.0.0.1:8000` (`BACKEND_PORT`) |
| AI-сервис | `127.0.0.1:8001` (`AI_SERVICE_PORT`) |
| Frontend | `127.0.0.1:5173` (`FRONTEND_PORT`) |
| Keycloak | `127.0.0.1:8180` (`KEYCLOAK_PORT`), консоль администратора `/admin` |
| PostgreSQL | `127.0.0.1:5433` (`POSTGRES_PORT`) |
| DWH | `127.0.0.1:5434` (`DWH_PORT`), база `dwh` |
| Trino | `https://127.0.0.1:8443` (`TRINO_PORT`) |

## Витрины DWH

При первом запуске контейнер `dwh` создаёт витрину `hr.dim_employee` и загружает 3 000 синтетических сотрудников 12 подразделений. Тестовые пользователи Keycloak есть среди сотрудников. Скрипты — `deploy/dwh/initdb/`, описание модели — [Платформа данных](docs/architecture/data-platform.md).

| Роль | Права | Пароль в `.env` |
|---|---|---|
| `dwh_reader` | только SELECT | `DWH_READER_PASSWORD` |
| `dwh_writer` | создание и загрузка витрин | `DWH_WRITER_PASSWORD` |

Численность подразделений, качество данных и права проверяет скрипт:

```bash
scripts/check-dwh.sh
```

Повторная загрузка данных:

```bash
docker compose exec dwh psql -U postgres -d dwh -f /docker-entrypoint-initdb.d/03-hr-dim-employee-load.sql
```

Скрипты создания ролей и таблиц выполняются только на пустом томе. После их изменения пересоздайте DWH, данные приложения и Keycloak при этом сохраняются:

```bash
docker compose rm -sf dwh && docker volume rm text2sql_dwh-data && docker compose up -d --wait dwh
```

## Trino

Trino выполняет SQL к витринам и подключается к DWH двумя каталогами: `dwh` — только чтение, `dwh_write` — загрузка. Конфигурация — `deploy/trino/etc/`. Вход только по HTTPS с паролем; сертификат и файл паролей создаёт контейнер `trino-secrets`, который затем завершается.

| Пользователь | Права | Пароль в `.env` |
|---|---|---|
| `svc-text2sql` | выполняет запросы от имени сотрудника, собственного доступа к данным не имеет | `TRINO_PASSWORD` |
| `etl` | загрузка витрин через `dwh_write` | `TRINO_ETL_PASSWORD` |

Консоль запросов от имени сотрудника `developer` (потребуется пароль `svc-text2sql`):

```bash
docker compose exec trino trino --server https://localhost:8443 --truststore-path /run/trino-secrets/ca.crt --user svc-text2sql --password --session-user developer
```

```sql
SELECT department_code, count(*) FROM dwh.hr.dim_employee GROUP BY 1;
```

До подключения OPA права задаёт файл `deploy/trino/etc/rules.json`: персональные данные не маскируются, строки по подразделению не фильтруются. После изменения конфигурации перезапустите Trino:

```bash
docker compose restart trino
```

## Проверки

```bash
cd backend && ./gradlew build
```

```bash
cd ai-service && uv run ruff check . && uv run pytest
```

```bash
npx @redocly/cli@2.82.0 lint --config docs/api/redocly.yaml
```

```bash
docker compose up -d --wait dwh && scripts/check-dwh.sh
```

```bash
docker compose up -d --build --wait trino && scripts/check-trino.py
```

Те же проверки выполняет CI (`.github/workflows/ci.yml`) для каждого Pull Request в `develop` и `main`.
