# Text-to-SQL · Angular

## Локальный запуск

Запустите инфраструктуру и бэкенд по [инструкции](../README.md#локальный-запуск).
В каталоге `frontend` выполните `npm ci`, затем `npm start`.
Откройте `http://127.0.0.1:5173/`. Keycloak на `http://127.0.0.1:8180`
запросит логин, пароль и одноразовый код. После входа откроется `/chat`.
Angular проксирует запросы `/api/**` на `http://127.0.0.1:8000`.

Страницы входа и привязки TOTP находятся в [теме Keycloak](../deploy/keycloak/themes/text2sql/login).
Образ также включает общие стили из `src/shared/ui`. После изменения темы или стилей
пересоберите Keycloak из корня проекта командой `docker compose up -d --build keycloak`
с тем же именем Compose-проекта, которое использовали при запуске.

## Структура фронтенда

```text
src/
  app/                 # корневой компонент и провайдеры Angular
    auth/              # интеграция с Keycloak и состояние сессии
    router/            # маршруты приложения
  pages/
    chat/ui/           # компоненты страницы чата
  widgets/             # крупные блоки интерфейса из компонентов нижних слоёв
  features/            # пользовательские действия, например отправка сообщения
  entities/            # бизнес-сущности, например чат и сообщение
  shared/
    api/generated/     # Angular-сервисы и типы, генерируемые Orval
    ui/                # общие UI-компоненты без привязки к страницам
```

Слой может импортировать код из любого слоя ниже себя в порядке
`app → pages → widgets → features → entities → shared`.
Слайсы внутри `widgets`, `features` и `entities` добавляются по мере реализации.

## Генерация клиента API

После изменения [контракта бэкенда](../docs/api/backend-api.yaml) выполните из папки `frontend`

```bash
npm run api:generate
```

Orval читает контракт напрямую и генерирует в `src/shared/api/generated/backend.ts`
типы, функции запросов на Angular `HttpClient`, запросы и мутации TanStack Query.
Для генерации запускать бэкенд не требуется.
Поток событий `streamRunEvents` исключён из генерации, так как для SSE нужен отдельный потоковый клиент.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
