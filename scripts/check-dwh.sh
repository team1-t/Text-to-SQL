#!/usr/bin/env bash
# Проверяет витрину hr.dim_employee в локальном DWH: численность подразделений, качество данных и права чтения.
# Использование: docker compose up -d --wait dwh && scripts/check-dwh.sh
set -euo pipefail

cd "$(dirname "$0")/.."

# Подключение по сети контейнера, а не через сокет: так проверяется и пароль роли.
query() {
  docker compose exec -T dwh sh -c \
    'PGPASSWORD="$DWH_READER_PASSWORD" psql -X -v ON_ERROR_STOP=1 -h "$(hostname)" -U dwh_reader -d dwh "$@"' psql "$@"
}

failed=0
check() { # check <описание> <ожидаемое> <полученное>
  if [[ "$2" == "$3" ]]; then
    echo "ok    $1"
  else
    echo "FAIL  $1"
    echo "      ожидалось: $2"
    echo "      получено:  $3"
    failed=1
  fi
}

echo "Сотрудники по подразделениям:"
query -c "SELECT department_code, count(*) AS employees,
                 count(*) FILTER (WHERE status = 'active') AS active,
                 count(*) FILTER (WHERE status = 'on_leave') AS on_leave,
                 count(*) FILTER (WHERE status = 'terminated') AS terminated
          FROM hr.dim_employee GROUP BY department_code ORDER BY employees DESC, department_code"

check "численность подразделений" \
  "ACCOUNTING=100 FINANCE=100 HR=80 IT=260 LEGAL=60 LOGISTICS=480 MARKETING=130 PROCUREMENT=120 PRODUCTION=900 SALES=420 SECURITY=50 SUPPORT=300" \
  "$(query -Atc "SELECT string_agg(department_code || '=' || n, ' ' ORDER BY department_code COLLATE \"C\")
                 FROM (SELECT department_code, count(*) AS n FROM hr.dim_employee GROUP BY 1) t")"

check "имена и типы колонок" \
  "employee_id bigint, full_name character varying, email character varying, department_code character varying, position_id integer, manager_id bigint, hire_date date, termination_date date, status character varying, city character varying" \
  "$(query -Atc "SELECT string_agg(column_name || ' ' || data_type, ', ' ORDER BY ordinal_position)
                 FROM information_schema.columns WHERE table_schema = 'hr' AND table_name = 'dim_employee'")"

check "у всех колонок есть описание" "0" \
  "$(query -Atc "SELECT count(*) FROM pg_attribute
                 WHERE attrelid = 'hr.dim_employee'::regclass AND attnum > 0 AND NOT attisdropped
                   AND col_description(attrelid, attnum) IS NULL")"

check "один руководитель в подразделении, остальные подчиняются ему" "0" \
  "$(query -Atc "SELECT count(*) FROM hr.dim_employee e
                 LEFT JOIN hr.dim_employee m ON m.employee_id = e.manager_id
                 WHERE (e.position_id = 5) <> (e.manager_id IS NULL)
                    OR (e.manager_id IS NOT NULL AND (m.position_id IS DISTINCT FROM 5
                                                      OR m.department_code <> e.department_code))")"

check "тестовые пользователи Keycloak есть в витрине" \
  "analyst=FINANCE developer=IT devhead=IT hrbp=HR secadmin=SECURITY steward=FINANCE" \
  "$(query -Atc "SELECT string_agg(split_part(email, '@', 1) || '=' || department_code, ' ' ORDER BY email COLLATE \"C\")
                 FROM hr.dim_employee WHERE email NOT LIKE 'employee%' AND status = 'active'")"

for statement in \
  "INSERT INTO hr.dim_employee SELECT * FROM hr.dim_employee LIMIT 0" \
  "UPDATE hr.dim_employee SET city = city" \
  "DELETE FROM hr.dim_employee" \
  "CREATE TABLE hr.probe (id int)" \
  "CREATE TEMP TABLE probe (id int)"; do
  if output="$(query -c "BEGIN; $statement; ROLLBACK;" 2>&1)"; then
    output="запрос выполнен"
  fi
  case "$output" in
    *"permission denied"*) output="permission denied" ;;
  esac
  check "dwh_reader не может: ${statement%% *} ${statement#* }" "permission denied" "$output"
done

exit "$failed"
