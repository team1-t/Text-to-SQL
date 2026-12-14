from fastapi.testclient import TestClient

ANALYZE_REQUEST = {
    "request_id": "5f0c2a1e-9d3b-4c1a-8e7f-2b6d9a0c4e11",
    "question": "Сколько сотрудников вышло на работу в сентябре?",
    "history": [],
    "clarifications": [],
    "scope": {"tables": ["dwh.hr.dim_employee"]},
    "today": "2026-12-05",
}


def test_health_does_not_require_token(client: TestClient) -> None:
    response = client.get("/v1/health")
    assert response.status_code == 200
    assert response.json() == {"status": "degraded", "indexed_objects": 0}


def test_pipeline_requires_service_token(client: TestClient) -> None:
    response = client.post("/v1/analyze", json=ANALYZE_REQUEST)
    assert response.status_code == 401
    assert response.headers["content-type"] == "application/problem+json"
    assert response.headers["www-authenticate"] == "Bearer"
    assert response.json()["code"] == "UNAUTHORIZED"


def test_wrong_token_is_rejected(client: TestClient) -> None:
    response = client.post("/v1/analyze", json=ANALYZE_REQUEST, headers={"Authorization": "Bearer wrong"})
    assert response.status_code == 401


def test_validation_error_uses_contract_code(client: TestClient, auth: dict[str, str]) -> None:
    request = {**ANALYZE_REQUEST, "scope": {"tables": ["no-dots"]}}
    response = client.post("/v1/analyze", json=request, headers=auth)
    assert response.status_code == 422
    body = response.json()
    assert body["code"] == "VALIDATION_FAILED"
    assert body["errors"][0]["field"].startswith("scope.tables")
    assert "no-dots" not in response.text


def test_operations_without_implementation_return_501(client: TestClient, auth: dict[str, str]) -> None:
    response = client.post("/v1/analyze", json=ANALYZE_REQUEST, headers=auth)
    assert response.status_code == 501
    assert response.json()["code"] == "INTERNAL_ERROR"
