# Платформа данных

Источники данных, порядок их загрузки в витрины и доступ к ним через Trino. Пользовательские запросы выполняются только к витринам DWH через каталог с правами только на чтение; к системам-источникам обращается только процесс загрузки.

## Поток данных

```mermaid
flowchart LR
    subgraph sources["Системы-источники (имитация)"]
        shr[("src_hr · PostgreSQL<br/>сотрудники, оплата труда")]:::ext
        spr[("src_projects · MongoDB<br/>проекты, назначения")]:::ext
        sfin[("src_finance · MinIO<br/>расходы")]:::ext
    end

    etl["ETL · dbt-trino<br/>пользователь etl"]:::internal
    be["Backend<br/>svc-text2sql от имени сотрудника"]:::internal
    trino["Trino"]:::enf

    subgraph marts["DWH · PostgreSQL"]
        mhr[("hr")]:::store
        mpr[("projects")]:::store
        mfin[("finance")]:::store
        mcom[("common")]:::store
    end

    shr -.->|"Только чтение"| trino
    spr -.-> trino
    sfin -.-> trino
    etl -->|"Запуск моделей"| trino
    be ==>|"SELECT"| trino
    trino ==>|"Каталог dwh:<br/>роль dwh_reader"| marts
    trino -->|"Каталог dwh_write:<br/>роль dwh_writer"| marts

    classDef internal fill:#EBF4FF,stroke:#2B6CB0,stroke-width:1px,color:#1A365D
    classDef store fill:#F0FFF4,stroke:#2F855A,stroke-width:1px,color:#1C4532
    classDef ext fill:#F7FAFC,stroke:#718096,stroke-width:1px,stroke-dasharray:4 3,color:#2D3748
    classDef enf fill:#FFFAF0,stroke:#C05621,stroke-width:2px,color:#7B341E
    style sources fill:none,stroke:#A0AEC0,stroke-dasharray:6 4
    style marts fill:none,stroke:#2F855A
```

Загрузка также демонстрирует федеративные запросы Trino: модель `projects.fact_assignment` объединяет данные MongoDB и PostgreSQL в одном запросе. Источник `src_finance` относится к расширенному MVP.

## Каталоги Trino

| Каталог | Коннектор | Роль в источнике | Доступ в Trino |
|---|---|---|---|
| `dwh` | PostgreSQL | `dwh_reader`: только SELECT в схемах витрин | сотрудники — согласно политикам OPA; `svc-text2sql` — только метаданные |
| `dwh_write` | PostgreSQL | `dwh_writer`: SELECT, INSERT, DELETE, CREATE в схемах витрин | только пользователь `etl` |
| `src_hr` | PostgreSQL | `src_reader`: только SELECT | только пользователь `etl` |
| `src_projects` | MongoDB | пользователь с ролью `read` | только пользователь `etl` |
| `src_finance` | Hive поверх MinIO | ключ с правом только на чтение | только пользователь `etl`, расширенный MVP |

Разделение каталогов `dwh` и `dwh_write` обеспечивает невозможность записи пользовательскими запросами на уровне самой базы данных, даже при ошибке в политиках Trino.

## Модель витрин

Витрины построены по схеме «звезда» с понятными наименованиями и описанием каждой колонки. Значения `pii` и `confidential` в комментариях — уровни конфиденциальности, которые используются в политиках доступа.

```mermaid
erDiagram
    dim_department ||--o{ dim_department : "подчинение"
    dim_department ||--o{ dim_employee : "сотрудники"
    dim_position ||--o{ dim_employee : "занимают"
    dim_employee ||--o{ fact_salary : "начисления"
    dim_date ||--o{ fact_salary : "период"
    dim_employee ||--o{ fact_assignment : "назначения"
    dim_project ||--o{ fact_assignment : "участники"
    dim_department ||--o{ dim_project : "проекты"
    dim_department ||--o{ fact_expense : "расходы"
    dim_project |o--o{ fact_expense : "расходы проекта"
    dim_date ||--o{ fact_expense : "дата"

    dim_department {
        varchar department_code PK
        varchar name
        varchar parent_code FK
        bigint head_employee_id
    }
    dim_position {
        int position_id PK
        varchar title
        smallint grade
        boolean is_head
    }
    dim_employee {
        bigint employee_id PK
        varchar full_name "pii"
        varchar email "pii"
        varchar department_code FK
        int position_id FK
        bigint manager_id
        date hire_date
        date termination_date
        varchar status "active, terminated, on_leave"
        varchar city
    }
    fact_salary {
        bigint employee_id FK
        varchar department_code FK
        int month_key FK
        numeric base_salary "confidential"
        numeric bonus "confidential"
    }
    dim_date {
        int date_key PK
        date full_date
        smallint year
        smallint quarter
        smallint month
        boolean is_workday
    }
    dim_project {
        bigint project_id PK
        varchar name
        varchar status
        varchar department_code FK
        date start_date
        date end_date
        numeric budget
    }
    fact_assignment {
        bigint employee_id FK
        bigint project_id FK
        varchar role
        smallint allocation_pct
        date date_from
        date date_to
    }
    fact_expense {
        bigint expense_id PK
        varchar department_code FK
        bigint project_id FK
        int date_key FK
        varchar category
        numeric amount
    }
```

| Схема | Таблицы |
|---|---|
| `hr` | `dim_department`, `dim_position`, `dim_employee`, `fact_salary` |
| `projects` | `dim_project`, `fact_assignment` |
| `finance` | `fact_expense` |
| `common` | `dim_date`, `value_dictionary` (расширенный MVP) |

Коды подразделений хранятся в верхнем регистре латиницей (`HR`, `IT`, `FINANCE`): по ним применяется фильтр строк. Колонка `department_code` в `fact_salary` хранится денормализованно для фильтра строк руководителей.

## Загрузка данных (ETL)

- Загрузка реализована SQL-моделями dbt-trino и выполняется ежесуточно в ночное время от имени пользователя `etl` в группе ресурсов `etl`. Модели читают каталоги систем-источников и записывают результат через каталог `dwh_write`.
- Актуальность данных в витринах — на конец предыдущих суток (T-1). На демонстрационном стенде загрузку можно запустить вручную.
- После загрузки backend запускает синхронизацию каталога метаданных.
- Описания колонок и уровни конфиденциальности ведутся в файлах `schema.yml` моделей dbt и импортируются в каталог метаданных из `manifest.json`. В расширенном MVP владельцы данных уточняют их в разделе администрирования; источник описания фиксируется в поле `db_table.description_source`.
- Справочник значений (расширенный MVP) формируется отдельной моделью dbt только для колонок с признаком `dictionary_allowed` и сохраняется в `common.value_dictionary`.

## Тестовые данные

- Текущее состояние: в локальном окружении создана витрина `hr.dim_employee`, доступная через каталоги Trino `dwh` и `dwh_write`. До подключения dbt её загружают SQL-скрипты `deploy/dwh/initdb/` с детерминированными синтетическими данными.
- Генератор на основе Faker с локалью ru_RU формирует данные по 3 000 сотрудникам, 12 подразделениям, проектам и расходам в соответствии с описанием условного заказчика.
- Дополнительно создаётся около 150 правдоподобных таблиц в отдельной схеме. При 20 таблицах все метаданные помещаются в контекст модели, и качество поиска метаданных не проверяется.
- Хранилище воспроизводится из систем-источников запуском загрузки, поэтому резервное копирование DWH на стенде не выполняется.

## Целевая архитектура

Используется корпоративное хранилище (Greenplum, ClickHouse или lakehouse на Iceberg), которым управляет подразделение data engineering. Сервис подключается к готовым витринам с ролью только на чтение и импортирует описания из корпоративного каталога данных (OpenMetadata, DataHub) или из dbt. Загрузка выполняется средствами Airflow, при необходимости большей актуальности — через CDC (Debezium).
