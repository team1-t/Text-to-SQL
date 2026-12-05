import pytest
from fastapi.testclient import TestClient

from text2sql_ai.config import Settings, get_settings
from text2sql_ai.main import create_app

SERVICE_TOKEN = "test-service-token"


@pytest.fixture
def settings() -> Settings:
    return Settings(_env_file=None, ai_service_token=SERVICE_TOKEN)


@pytest.fixture
def client(settings: Settings) -> TestClient:
    app = create_app()
    app.dependency_overrides[get_settings] = lambda: settings
    return TestClient(app)


@pytest.fixture
def auth() -> dict[str, str]:
    return {"Authorization": f"Bearer {SERVICE_TOKEN}"}


@pytest.fixture
def anyio_backend() -> str:
    return "asyncio"
