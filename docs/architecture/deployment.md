# Развёртывание

MVP разворачивается средствами Docker Compose на одной виртуальной машине (демонстрационный стенд). Разделение на сети ограничивает сетевой доступ компонентов только необходимыми соединениями; аутентификация соединений описана в документе [Безопасность](security.md#аутентификация-компонентов).

## Схема стенда

```mermaid
flowchart TB
    user(["Браузер пользователя"]):::person
    llm["Языковая модель<br/>внешний API"]:::ext

    subgraph vm["Демонстрационный стенд"]
        nginx["nginx<br/>Web-приложение, прокси"]:::internal

        subgraph appnet["Сеть app"]
            kc["Keycloak"]:::internal
            be["Backend"]:::internal
            ai["AI-сервис"]:::internal
            pg[("PostgreSQL")]:::store
        end

        subgraph querynet["Сеть query"]
            opa["OPA"]:::enf
            trino["Trino"]:::enf
        end

        subgraph storagenet["Сеть storage"]
            dwh[("DWH")]:::store
            src[("Системы-источники")]:::ext
            etl["ETL"]:::internal
        end
    end

    user -->|"HTTPS"| nginx
    nginx --> kc
    nginx --> be
    be --> kc
    be --> pg
    be --> ai
    ai --> pg
    ai -->|"HTTPS, ключ API"| llm
    be ==>|"TLS"| trino
    be -.->|"Пакет политик"| opa
    opa <==> trino
    trino ==> dwh
    trino -.-> src
    etl -->|"TLS"| trino

    classDef person fill:#FFFFFF,stroke:#4A5568,stroke-width:1px,color:#1A202C
    classDef internal fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef store fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
    classDef ext fill:#F7FAFC,stroke:#718096,stroke-width:1px,stroke-dasharray:4 3,color:#2D3748
    classDef enf fill:#FFFAF0,stroke:#C05621,stroke-width:2px,color:#7B341E
    style vm fill:none,stroke:#4A5568
    style appnet fill:none,stroke:#2B6CB0,stroke-dasharray:6 4
    style querynet fill:none,stroke:#C05621,stroke-dasharray:6 4
    style storagenet fill:none,stroke:#2F855A,stroke-dasharray:6 4
```

Trino подключён к сетям query и storage, на схеме он показан в одной из них. ETL обращается к Trino через сеть storage и не имеет сетевого доступа к OPA и backend. Точный состав сетей приведён в таблице ниже.

## Сети и ресурсы

| Сервис | edge | app | query | storage | интернет | RAM |
|---|:---:|:---:|:---:|:---:|:---:|---|
| nginx: Web-приложение, прокси | ● | ● | | | | 64 МБ |
| Keycloak | | ● | | | | 1 ГБ |
| Backend | | ● | ● | | | 1 ГБ |
| AI-сервис | | ● | | | ● | 1 ГБ |
| PostgreSQL: app, ai, keycloak | | ● | | | | 512 МБ |
| OPA | | | ● | | | 128 МБ |
| Trino | | | ● | ● | | 4 ГБ |
| DWH (PostgreSQL) | | | | ● | | 512 МБ |
| Системы-источники: src-hr (PostgreSQL), src-projects (MongoDB) | | | | ● | | 1 ГБ |
| ETL (dbt-trino по расписанию) | | | | ● | | 256 МБ |

Стенду требуется около 10 ГБ оперативной памяти; языковая модель на нём не размещается. Доступ в интернет есть только у AI-сервиса — для обращения к API языковой модели.

## Внешняя публикация

Наружу открыт только nginx (порт 443). Web-приложение, API и Keycloak работают на одном источнике (origin), поэтому настройка CORS не требуется. Внутренние порты: backend — 8000 (публичный API под префиксом `/api/v1`), AI-сервис — 8001 (только из сети app). При локальной разработке без nginx эти порты используются напрямую; адреса совпадают с указанными в контрактах [API](../api/README.md).

| Путь | Назначение | Публикуется |
|---|---|---|
| `/` | статические файлы Web-приложения, заголовки CSP | да |
| `/api/` | REST API и SSE backend; ограничение частоты `limit_req` | да |
| `/realms/`, `/resources/` | вход через Keycloak | да |
| `/admin/` Keycloak | консоль администрирования | нет; доступ только из внутренней сети стенда |
| `/internal/opa/` backend | пакет политик | нет; отдельный внутренний порт в сети query |
| интерфейс Trino | мониторинг запросов | нет |
| порт управления Keycloak 9000 | проверки готовности | нет |

## TLS и секреты

- Trino работает по HTTPS с сертификатом, выпущенным собственным удостоверяющим центром стенда; backend и ETL проверяют сертификат (`SSLVerification=FULL`).
- Секреты передаются через Docker secrets и не хранятся в репозитории и переменных окружения образов.

| Секрет | Потребитель |
|---|---|
| пароли `svc-text2sql` и `etl`, файл паролей Trino (bcrypt) | backend, ETL, Trino |
| общий секрет внутреннего взаимодействия Trino | Trino |
| ключ и сертификат TLS Trino, сертификат удостоверяющего центра | Trino, backend, ETL |
| токен пакета политик | backend, OPA |
| сервисный токен AI-сервиса | backend, AI-сервис |
| ключ API языковой модели | AI-сервис |
| пароли ролей PostgreSQL | backend, AI-сервис, Keycloak, Trino |
| пароль администратора Keycloak | Keycloak |

## Порядок запуска

Стрелка означает ожидание готовности сервиса (`depends_on: condition: service_healthy`).

```mermaid
flowchart LR
    pg[("PostgreSQL")]:::store --> kc["Keycloak"]:::internal
    pg --> be["Backend"]:::internal
    pg --> ai["AI-сервис"]:::internal
    kc --> be
    dwh[("DWH")]:::store --> trino["Trino"]:::enf
    trino --> be
    trino --> etl["ETL"]:::internal
    be --> nginx["nginx"]:::internal
    be -.->|"После запуска backend"| opa["OPA"]:::enf

    classDef internal fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef store fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
    classDef enf fill:#FFFAF0,stroke:#C05621,stroke-width:2px,color:#7B341E
```

OPA не задерживает запуск backend: пакет политик запрашивается после того, как backend стал доступен. До загрузки пакета OPA не разрешает ни одной операции, что соответствует безопасному поведению по умолчанию.

| Сервис | Проверка готовности |
|---|---|
| PostgreSQL, DWH | `pg_isready` |
| Keycloak | `/health/ready` на порту управления 9000 (параметр `health-enabled`) |
| Trino | `/v1/info` |
| Backend | `/actuator/health` |
| OPA | `/health?bundles` — пакет политик активирован; используется в проверке стенда перед демонстрацией |

Версии всех образов фиксируются, тег `:latest` не используется. Версии Trino и библиотеки `trino-parser` должны совпадать. Используется Trino 484: в этой версии появился параметр `opa.identity.extra-credentials-keys`, через который JWT сотрудника передаётся в OPA ([ADR-0006](../adr/0006-authenticated-impersonation.md)). Библиотека `trino-parser` 484 требует Java 25, поэтому версия Java для backend согласуется до реализации SQL Guard. Конфигурация realm Keycloak импортируется при первом запуске (`--import-realm`); при наличии realm импорт пропускается.

## Резервное копирование и восстановление

| Объект | Стенд (Core MVP) | Целевая архитектура |
|---|---|---|
| БД приложения и Keycloak | `pg_dump` ежесуточно в 03:00, хранение 7 дней, шифрование архива | непрерывное архивирование WAL, восстановление на момент времени |
| DWH | не копируется: воспроизводится из систем-источников запуском загрузки | резервное копирование средствами корпоративного хранилища |
| Конфигурация (realm, Trino, OPA, политики, dbt) | в репозитории, без секретов | GitOps |
| Секреты | хранятся вне репозитория у администратора стенда | Vault |
| Журнал аудита | в составе БД приложения | дополнительно в SIEM |

| Показатель | Стенд | Целевая архитектура |
|---|---|---|
| RPO (допустимая потеря данных) | 24 часа | 15 минут |
| RTO (время восстановления) | 4 часа | 1 час |
| Проверка восстановления | однократно перед демонстрацией | ежеквартально |

Порядок восстановления стенда: развернуть контейнеры, восстановить БД приложения и Keycloak из последнего архива, запустить загрузку DWH, выполнить проверку стенда.

## CI/CD

```mermaid
flowchart TB
    pr["Pull Request в develop"]:::step --> checks["Статический анализ,<br/>модульные и интеграционные тесты"]:::step
    checks --> secscan["Проверки безопасности<br/>Dependabot, Trivy, JaCoCo, opa test"]:::step
    secscan --> review["Код-ревью"]:::step
    review --> merge["Слияние в develop"]:::step
    merge --> build["Сборка образов,<br/>публикация в GHCR"]:::step
    merge --> docs["Сборка документации"]:::step
    build --> deploy["Обновление стенда<br/>docker compose pull, up -d"]:::final
    nightly["Ежесуточный запуск"]:::step --> evalset["Оценочный набор<br/>и набор безопасности"]:::final

    classDef step fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef final fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
```

- Порог покрытия JaCoCo для модулей `sqlguard` и `access` — не менее 80%: ошибка в этих модулях может привести к утечке данных.
- Политики OPA покрываются тестами `opa test`, включая случаи недействительного JWT, устаревшего пакета и конфликтующих политик.
- Интеграционные тесты запускают PostgreSQL и Trino средствами Testcontainers.

Сравнение уровней реализации приведено в документе [Объём реализации](implementation-scope.md).
