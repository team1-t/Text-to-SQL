# MyApp

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.3.0.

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

Запусти бэкенд по [инструкции](../backend/README.md), затем выполни из папки `frontend`:

```bash
npm run api:generate
```

Команда выгружает OpenAPI из `http://localhost:8081/v3/api-docs.yaml` в
`docs/api/backend.openapi.yaml` и генерирует в `src/shared/api/generated/backend.ts`
типы, функции запросов на Angular `HttpClient`, запросы и мутации TanStack Query.
Адрес Swagger можно переопределить переменной `OPENAPI_URL`.
При запуске через `ng serve` запросы к `/api/**` проксируются на `http://localhost:8081`.

## Development server

To start a local development server, run:

```bash
ng serve
```

Once the server is running, open `http://localhost:5173/`. Keycloak serves the corporate sign-in page when a session is needed. After sign-in, the application opens `/chat`.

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
