-- Витрина hr.dim_employee: одна строка — один сотрудник.
-- Имена и типы колонок соответствуют docs/architecture/data-platform.md; по ним витрину читает Trino.
SET ROLE dwh_writer;

CREATE TABLE hr.dim_employee (
    employee_id      bigint  PRIMARY KEY,
    full_name        varchar NOT NULL,         -- pii
    email            varchar NOT NULL UNIQUE,  -- pii
    department_code  varchar NOT NULL CHECK (department_code ~ '^[A-Z0-9_]{1,32}$'),
    position_id      integer NOT NULL,
    manager_id       bigint,
    hire_date        date    NOT NULL,
    termination_date date,
    status           varchar NOT NULL CHECK (status IN ('active', 'terminated', 'on_leave')),
    city             varchar NOT NULL,
    CHECK ((status = 'terminated') = (termination_date IS NOT NULL)),
    CHECK (termination_date >= hire_date)
);

COMMENT ON TABLE hr.dim_employee IS 'Справочник сотрудников, включая уволенных';
COMMENT ON COLUMN hr.dim_employee.employee_id IS 'Идентификатор сотрудника';
COMMENT ON COLUMN hr.dim_employee.full_name IS 'Фамилия, имя и отчество';
COMMENT ON COLUMN hr.dim_employee.email IS 'Рабочая электронная почта';
COMMENT ON COLUMN hr.dim_employee.department_code IS 'Код подразделения, например IT';
COMMENT ON COLUMN hr.dim_employee.position_id IS 'Идентификатор должности';
COMMENT ON COLUMN hr.dim_employee.manager_id IS 'Идентификатор руководителя; не заполнен у руководителей подразделений';
COMMENT ON COLUMN hr.dim_employee.hire_date IS 'Дата выхода на работу';
COMMENT ON COLUMN hr.dim_employee.termination_date IS 'Дата увольнения; заполнена только у уволенных';
COMMENT ON COLUMN hr.dim_employee.status IS 'Статус: active — работает, on_leave — в длительном отпуске, terminated — уволен';
COMMENT ON COLUMN hr.dim_employee.city IS 'Город работы';
