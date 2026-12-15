-- Загрузка hr.dim_employee синтетическими данными: 3 000 сотрудников, 12 подразделений.
-- Скрипт можно запускать повторно: витрина перезаписывается целиком, результат всегда одинаковый,
-- потому что значения вычисляются из md5(номер сотрудника), а не из random().
-- Временная замена ETL: после подключения Trino витрину будет загружать модель dbt.
SET ROLE dwh_writer;

BEGIN;

DELETE FROM hr.dim_employee;

WITH params AS (
    SELECT DATE '2012-01-01' AS first_hire_date,
           DATE '2026-11-30' AS snapshot_date
),
departments (department_code, headcount) AS (
    VALUES ('PRODUCTION', 900), ('LOGISTICS', 480), ('SALES', 420), ('SUPPORT', 300),
           ('IT', 260), ('MARKETING', 130), ('PROCUREMENT', 120), ('FINANCE', 100),
           ('ACCOUNTING', 100), ('HR', 80), ('LEGAL', 60), ('SECURITY', 50)
),
-- Тестовые пользователи realm (deploy/keycloak/text2sql-realm.json). Номер 1 в подразделении — руководитель.
demo_users (department_code, n, full_name, email, position_id) AS (
    VALUES ('IT', 1, 'Кузнецов Олег Андреевич', 'devhead@text2sql.test', 5),
           ('IT', 2, 'Попов Илья Сергеевич', 'developer@text2sql.test', 3),
           ('FINANCE', 1, 'Соколов Дмитрий Павлович', 'steward@text2sql.test', 5),
           ('FINANCE', 2, 'Волкова Мария Игоревна', 'analyst@text2sql.test', 3),
           ('HR', 2, 'Смирнова Анна Викторовна', 'hrbp@text2sql.test', 4),
           ('SECURITY', 2, 'Морозова Елена Олеговна', 'secadmin@text2sql.test', 4)
),
names AS (
    SELECT ARRAY['Иванов', 'Петров', 'Сидоров', 'Васильев', 'Новиков', 'Фёдоров', 'Михайлов', 'Алексеев',
                 'Лебедев', 'Семёнов', 'Егоров', 'Павлов', 'Козлов', 'Степанов', 'Николаев', 'Орлов',
                 'Андреев', 'Макаров', 'Никитин', 'Захаров', 'Зайцев', 'Соловьёв', 'Борисов', 'Яковлев',
                 'Григорьев', 'Романов', 'Воробьёв', 'Сергеев', 'Фролов', 'Александров', 'Дмитриев', 'Королёв',
                 'Гусев', 'Киселёв', 'Ильин', 'Максимов', 'Поляков', 'Сорокин', 'Виноградов', 'Ковалёв'] AS surnames,
           ARRAY['Александр', 'Дмитрий', 'Максим', 'Сергей', 'Андрей', 'Алексей', 'Артём', 'Илья', 'Кирилл', 'Михаил',
                 'Никита', 'Матвей', 'Роман', 'Егор', 'Иван', 'Денис', 'Евгений', 'Павел', 'Олег', 'Виктор'] AS male_names,
           ARRAY['Анна', 'Мария', 'Елена', 'Дарья', 'Алина', 'Ирина', 'Екатерина', 'Полина', 'Ольга', 'Юлия',
                 'Татьяна', 'Наталья', 'Виктория', 'Ксения', 'Светлана', 'Марина', 'Вера', 'Софья', 'Людмила', 'Нина'] AS female_names,
           ARRAY['Александров', 'Дмитриев', 'Сергеев', 'Андреев', 'Алексеев', 'Михайлов',
                 'Иванов', 'Павлов', 'Олегов', 'Викторов', 'Николаев', 'Владимиров'] AS patronymics,
           ARRAY['Москва', 'Москва', 'Москва', 'Санкт-Петербург', 'Санкт-Петербург', 'Казань',
                 'Екатеринбург', 'Новосибирск', 'Нижний Новгород', 'Самара'] AS cities
),
numbered AS (
    SELECT row_number() OVER (ORDER BY n, department_code COLLATE "C") AS employee_id, department_code, n
    FROM departments, generate_series(1, headcount) AS n
),
hashed AS (
    SELECT *, md5(employee_id::text) AS h,
           CASE WHEN n > 1 THEN first_value(employee_id) OVER (PARTITION BY department_code ORDER BY n) END AS manager_id
    FROM numbered
),
-- Восемь независимых чисел 0–65535 на сотрудника
randomized AS (
    SELECT employee_id, department_code, n, manager_id,
           ('x' || substr(h, 1, 4))::bit(16)::int AS r_gender,
           ('x' || substr(h, 5, 4))::bit(16)::int AS r_surname,
           ('x' || substr(h, 9, 4))::bit(16)::int AS r_name,
           ('x' || substr(h, 13, 4))::bit(16)::int AS r_patronymic,
           ('x' || substr(h, 17, 4))::bit(16)::int AS r_hire,
           ('x' || substr(h, 21, 4))::bit(16)::int AS r_status,
           ('x' || substr(h, 25, 4))::bit(16)::int AS r_termination,
           ('x' || substr(h, 29, 4))::bit(16)::int AS r_other
    FROM hashed
),
employees AS (
    SELECT r.*, p.snapshot_date,
           p.first_hire_date + r.r_hire % (p.snapshot_date - p.first_hire_date + 1) AS hire_date,
           r.r_gender % 2 = 0 AS is_male
    FROM randomized r, params p
),
with_status AS (
    SELECT e.*,
           CASE
               WHEN n <= 2 THEN 'active'
               WHEN r_status % 100 < 8 AND hire_date <= snapshot_date - 30 THEN 'terminated'
               WHEN r_status % 100 BETWEEN 8 AND 10 THEN 'on_leave'
               ELSE 'active'
           END AS status
    FROM employees e
)
INSERT INTO hr.dim_employee (employee_id, full_name, email, department_code, position_id, manager_id,
                             hire_date, termination_date, status, city)
SELECT s.employee_id,
       COALESCE(d.full_name, concat_ws(' ',
           surnames[1 + r_surname % cardinality(surnames)] || CASE WHEN is_male THEN '' ELSE 'а' END,
           CASE WHEN is_male THEN male_names[1 + r_name % cardinality(male_names)]
                ELSE female_names[1 + r_name % cardinality(female_names)] END,
           patronymics[1 + r_patronymic % cardinality(patronymics)] || CASE WHEN is_male THEN 'ич' ELSE 'на' END)),
       COALESCE(d.email, 'employee' || lpad(s.employee_id::text, 4, '0') || '@text2sql.test'),
       s.department_code,
       -- 1 — стажёр, 2 — младший специалист, 3 — специалист, 4 — ведущий специалист, 5 — руководитель подразделения
       COALESCE(d.position_id, CASE
           WHEN s.n = 1 THEN 5
           WHEN r_other % 100 < 5 THEN 1
           WHEN r_other % 100 < 35 THEN 2
           WHEN r_other % 100 < 80 THEN 3
           ELSE 4
       END),
       s.manager_id,
       s.hire_date,
       CASE WHEN s.status = 'terminated'
            THEN s.hire_date + 30 + r_termination % (s.snapshot_date - s.hire_date - 30 + 1) END,
       s.status,
       cities[1 + (r_other / 100) % cardinality(cities)]
FROM with_status s
CROSS JOIN names
LEFT JOIN demo_users d USING (department_code, n);

COMMIT;

ANALYZE hr.dim_employee;
