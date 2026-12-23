#!/usr/bin/env python3
"""Проверяет локальный Trino: вход по HTTPS, чтение и загрузку витрин, запреты и пределы запросов.

Использование: docker compose up -d --wait trino && scripts/check-trino.py
"""

import base64
import json
import os
import ssl
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BACKEND, ETL, EMPLOYEE = "svc-text2sql", "etl", "developer"


def settings():
    values = {}
    env_file = ROOT / ".env"
    if env_file.exists():
        for line in env_file.read_text(encoding="utf-8").splitlines():
            name, separator, value = line.partition("=")
            if separator and not name.startswith("#"):
                values[name.strip()] = value.strip().strip("'\"")
    return {**values, **os.environ}


def container_file(path):
    command = ["docker", "compose", "exec", "-T", "trino", "cat", path]
    return subprocess.run(command, cwd=ROOT, check=True, capture_output=True, text=True).stdout


env = settings()
url = f"https://127.0.0.1:{env.get('TRINO_PORT', '8443')}"
passwords = {BACKEND: env["TRINO_PASSWORD"], ETL: env["TRINO_ETL_PASSWORD"]}
tls = ssl.create_default_context(cadata=container_file("/run/trino-secrets/ca.crt"))


def request(address, body=None, headers=None):
    call = urllib.request.Request(address, data=body, headers=headers or {})
    with urllib.request.urlopen(call, context=tls, timeout=60) as response:
        return json.load(response)


def query(sql, user=BACKEND, session_user=None, password=None):
    """Возвращает строки результата или текст ошибки. session_user — сотрудник, от имени которого идёт запрос."""
    credentials = base64.b64encode(f"{user}:{password or passwords[user]}".encode()).decode()
    headers = {
        "Authorization": f"Basic {credentials}",
        "X-Trino-User": session_user or user,
        "X-Trino-Source": "check-trino",
    }
    rows = []
    try:
        page = request(f"{url}/v1/statement", sql.encode(), headers)
        while True:
            rows += page.get("data", [])
            if "error" in page:
                return page["error"]["message"]
            if "nextUri" not in page:
                return rows
            time.sleep(0.02)
            page = request(page["nextUri"], headers=headers)
    except urllib.error.HTTPError as error:
        return f"HTTP {error.code}: {error.read().decode(errors='replace').strip()}"


failed = False


def check(name, passed, got):
    global failed
    print(f"{'ok  ' if passed else 'FAIL'}  {name}")
    if not passed:
        failed = True
        print(f"      получено: {got}")


def expect(name, wanted, sql, **options):
    got = query(sql, **options)
    check(name, got == wanted, got)


def denied(name, sql, reason="Access Denied", **options):
    got = query(sql, **options)
    check(f"запрещено: {name}", isinstance(got, str) and reason in got, got)


employee = {"session_user": EMPLOYEE}

expect("сотрудник читает витрину через backend", [[3000]], "SELECT count(*) FROM dwh.hr.dim_employee", **employee)
expect(
    "типы колонок витрины в Trino",
    [
        ["employee_id", "bigint"], ["full_name", "varchar"], ["email", "varchar"], ["department_code", "varchar"],
        ["position_id", "integer"], ["manager_id", "bigint"], ["hire_date", "date"], ["termination_date", "date"],
        ["status", "varchar"], ["city", "varchar"],
    ],
    "SELECT column_name, data_type FROM dwh.information_schema.columns "
    "WHERE table_schema = 'hr' AND table_name = 'dim_employee' ORDER BY ordinal_position",
    **employee,
)
expect("сотруднику видны только схемы витрин", [["hr"]], "SHOW SCHEMAS FROM dwh", **employee)

denied("вход с неверным паролем", "SELECT 1", reason="HTTP 401", password="wrong")
denied("backend читает данные от своего имени", "SELECT count(*) FROM dwh.hr.dim_employee")
denied("backend действует от имени etl", "SELECT 1", session_user=ETL)
denied("etl действует от имени сотрудника", "SELECT 1", user=ETL, session_user=EMPLOYEE)
denied("сотрудник изменяет витрину", "DELETE FROM dwh.hr.dim_employee WHERE employee_id = 0", **employee)
denied("сотрудник создаёт таблицу", "CREATE TABLE dwh.hr.check_trino AS SELECT 1 AS id", **employee)
denied("сотрудник обращается к каталогу загрузки", "SELECT count(*) FROM dwh_write.hr.dim_employee", **employee)
denied(
    "сотрудник передаёт SQL в DWH в обход проверок",
    "SELECT * FROM TABLE(dwh.system.query(query => 'SELECT 1 AS id'))",
    **employee,
)
denied("сотрудник ослабляет предел запроса", "SET SESSION query_max_execution_time = '1h'", **employee)

denied("сотрудник видит чужие запросы", "SELECT query FROM system.runtime.queries", **employee)
denied("etl видит чужие запросы", "SELECT query FROM system.runtime.queries", user=ETL)

limits = "SHOW SESSION LIKE 'query_max_execution_time'"
for name, wanted, options in (("сотрудника", "30s", employee), ("загрузки", "30m", {"user": ETL})):
    got = query(limits, **options)
    check(f"предел времени для {name}: {wanted}", isinstance(got, list) and got and got[0][1] == wanted, got)

# dbt читает описания таблиц из служебного каталога при каждом запуске моделей.
comments = query(
    "SELECT table_name FROM system.metadata.table_comments WHERE catalog_name = 'dwh_write' AND schema_name = 'hr'",
    user=ETL,
)
check("etl читает описания таблиц, необходимые dbt", ["dim_employee"] in comments, comments)

table = "hr.check_trino"
query(f"DROP TABLE IF EXISTS dwh_write.{table}", user=ETL)
try:
    created = query(f"CREATE TABLE dwh_write.{table} AS SELECT 1 AS id", user=ETL)
    check("etl создаёт таблицу через dwh_write", created == [[1]], created)
    expect("новая таблица сразу доступна сотруднику на чтение", [[1]], f"SELECT id FROM dwh.{table}", **employee)
finally:
    dropped = query(f"DROP TABLE IF EXISTS dwh_write.{table}", user=ETL)
    check("etl удаляет таблицу", dropped == [], dropped)

sys.exit(failed)
