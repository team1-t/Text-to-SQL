# Text-to-SQL

Внутренний сервис, который отвечает на вопросы сотрудников на естественном языке: формирует SQL для Trino, проверяет его и выполняет с правами сотрудника. Документация — [docs/README.md](docs/README.md).

## Структура проекта

| Каталог | Содержание |
|---|---|
| `backend/` | Spring Boot 3, модульный монолит; интерфейсы контроллеров генерируются из контракта |
| `ai-service/` | FastAPI; модели Pydantic генерируются из контракта |
| `frontend/` | Angular |
| `docs/` | требования, архитектура, ADR, контракты API (`docs/api/`) |
| `deploy/` | конфигурация локального окружения: инициализация PostgreSQL, realm Keycloak |
| `scripts/` | вспомогательные скрипты |
| `compose.yaml` | локальная инфраструктура: PostgreSQL и Keycloak |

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
   docker compose up -d --wait
   ```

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

## Порты

| Сервис | Адрес |
|---|---|
| Backend | `127.0.0.1:8000` (`BACKEND_PORT`) |
| AI-сервис | `127.0.0.1:8001` (`AI_SERVICE_PORT`) |
| Frontend | `127.0.0.1:5173` (`FRONTEND_PORT`) |
| Keycloak | `127.0.0.1:8180` (`KEYCLOAK_PORT`), консоль администратора `/admin` |
| PostgreSQL | `127.0.0.1:5433` (`POSTGRES_PORT`) |

Порт 8080 оставлен для Trino.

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

Те же проверки выполняет CI (`.github/workflows/ci.yml`) для каждого Pull Request в `develop` и `main`.
