# Локальный бэкенд

Из корня репозитория запусти Spring Boot, PostgreSQL и тестовый Keycloak:

```powershell
docker compose -f backend/compose.yaml up --build -d
```

- Swagger UI доступен без входа на `http://localhost:8081/swagger-ui.html`.
- Издатель JWT — `http://localhost:8180/realms/text2sql`.
- OIDC-клиент `text2sql-web` использует Authorization Code + PKCE (S256).
  Разрешены локальный адрес клиента `http://localhost:5173` и точный callback Swagger UI.
- Клиент `text2sql-web` использует тему входа `text2sql`. Если realm был импортирован
  раньше, в консоли Keycloak открой **Clients → text2sql-web → Settings** и выбери
  `text2sql` в поле **Login theme**. Новый стенд получает эту настройку из импорта.
- Для вызова API передавай access token с аудиторией `text2sql-api`
  в заголовке `Authorization: Bearer <token>`.

Realm импортирует тестовые учётки `employee-a`, `employee-b`, `data-steward` и
`security-admin`. Их пароль указан в [конфигурации тестового realm](docker/keycloak/text2sql-realm.json).
Эти учётки предназначены для локального стенда.

При первом входе Keycloak попросит привязать приложение-аутентификатор по QR-коду
и ввести код из приложения. При последующих входах после пароля нужен текущий
шестизначный код. Привязка сохраняется в томе `keycloak-data`.

Чтобы вызвать защищённую операцию в Swagger UI, нажми **Authorize**, выбери
`openid` и войди в Keycloak тестовой учёткой. Затем открой нужную операцию и
нажми **Try it out** → **Execute**. После смены учётки выйди также из сессии
Keycloak или используй отдельное приватное окно браузера.

Если меняется порт Swagger в уже импортированном realm, обнови у клиента
`text2sql-web` **Valid redirect URIs** и **Web origins**. Для порта
`8081` это `http://localhost:8081/swagger-ui/oauth2-redirect.html` и
`http://localhost:8081` соответственно.

Доступ к API можно проверить на создании чата (`POST /api/v1/chats`) и
чтении его истории (`GET /api/v1/chats/{chatId}/messages`). Защищённый маршрут
без токена возвращает `401`, история чужого чата — `404`. Список чатов содержит
только чаты текущего пользователя.

Блокировка через `POST /api/v1/admin/users/{login}/block` требует роль
`security_admin` и применяется к локальному профилю, который создаётся при
первом защищённом запросе пользователя. Следующий запрос от заблокированного
профиля получает `403` даже с действительным токеном.

Из папки `backend/` автотесты запускаются командой `.\mvnw.cmd test` на Java 17.
