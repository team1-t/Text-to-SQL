"""Проверка соответствия маршрутов FastAPI контракту docs/api/ai-service-api.yaml."""

from pathlib import Path

import yaml
from fastapi.testclient import TestClient

CONTRACT = Path(__file__).resolve().parents[2] / "docs" / "api" / "ai-service-api.yaml"
METHODS = {"get", "post", "put", "patch", "delete"}


def operations(spec: dict, prefix: str = "") -> dict[tuple[str, str], str]:
    return {
        (method.upper(), prefix + path): operation["operationId"]
        for path, item in spec["paths"].items()
        for method, operation in item.items()
        if method in METHODS
    }


def test_routes_match_contract(client: TestClient) -> None:
    contract = yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))
    implemented = client.get("/v1/openapi.json").json()
    assert operations(implemented) == operations(contract, prefix="/v1")


def test_protected_operations_match_contract(client: TestClient) -> None:
    contract = yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))
    implemented = client.get("/v1/openapi.json").json()
    public_in_contract = {
        ("GET" if "get" in item else "POST", "/v1" + path)
        for path, item in contract["paths"].items()
        if any(op.get("security") == [] for op in item.values() if isinstance(op, dict))
    }
    public_in_app = {
        (method.upper(), path)
        for path, item in implemented["paths"].items()
        for method, operation in item.items()
        if not operation.get("security")
    }
    assert public_in_app == public_in_contract
