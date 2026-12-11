"""Точка входа: uv run uvicorn --app-dir src text2sql_ai.main:app --port 8001."""

from fastapi import FastAPI

from text2sql_ai.errors import install_handlers
from text2sql_ai.routes import pipeline_router, service_router

API_PREFIX = "/v1"


def create_app() -> FastAPI:
    app = FastAPI(
        title="Text-to-SQL AI Service API",
        version="0.1.0",
        description="Реализация контракта docs/api/ai-service-api.yaml. Вызывается только backend.",
        openapi_url=f"{API_PREFIX}/openapi.json",
        docs_url=f"{API_PREFIX}/docs",
        redoc_url=None,
    )
    app.include_router(pipeline_router, prefix=API_PREFIX)
    app.include_router(service_router, prefix=API_PREFIX)
    install_handlers(app)
    return app


app = create_app()
