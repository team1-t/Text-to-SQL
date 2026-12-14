"""Маршруты по контракту docs/api/ai-service-api.yaml."""

from typing import Annotated, Any

from fastapi import APIRouter, Depends

from text2sql_ai.config import Settings, get_settings
from text2sql_ai.contract.models import (
    AnalyzeRequest,
    AnalyzeResponse,
    GenerateRequest,
    Health,
    IndexRequest,
    IndexResponse,
    Problem,
    RepairRequest,
    SqlResponse,
)
from text2sql_ai.pipeline import Pipeline, get_pipeline
from text2sql_ai.security import require_service_token

PROBLEM_RESPONSES: dict[int | str, dict[str, Any]] = {
    status: {"model": Problem, "content": {"application/problem+json": {}}, "description": description}
    for status, description in {
        401: "Сервисный токен отсутствует или неверен",
        422: "Ошибка валидации запроса",
        502: "Ответ языковой модели не удалось разобрать",
        503: "Языковая модель или индекс недоступны",
    }.items()
}

PipelineDep = Annotated[Pipeline, Depends(get_pipeline)]

pipeline_router = APIRouter(dependencies=[Depends(require_service_token)], responses=PROBLEM_RESPONSES)
service_router = APIRouter()


@pipeline_router.post("/analyze", operation_id="analyzeQuestion", response_model_exclude_none=True, tags=["pipeline"])
async def analyze(request: AnalyzeRequest, pipeline: PipelineDep) -> AnalyzeResponse:
    return await pipeline.analyze(request)


@pipeline_router.post("/generate", operation_id="generateSql", response_model_exclude_none=True, tags=["pipeline"])
async def generate(request: GenerateRequest, pipeline: PipelineDep) -> SqlResponse:
    return await pipeline.generate(request)


@pipeline_router.post("/repair", operation_id="repairSql", response_model_exclude_none=True, tags=["pipeline"])
async def repair(request: RepairRequest, pipeline: PipelineDep) -> SqlResponse:
    return await pipeline.repair(request)


@pipeline_router.post("/index", operation_id="updateIndex", response_model_exclude_none=True, tags=["index"])
async def index(request: IndexRequest, pipeline: PipelineDep) -> IndexResponse:
    return await pipeline.index(request)


@service_router.get("/health", operation_id="getHealth", response_model_exclude_none=True, tags=["service"])
async def health(settings: Annotated[Settings, Depends(get_settings)], pipeline: PipelineDep) -> Health:
    return Health(
        status="ok" if settings.llm_configured else "degraded",
        llm_model=settings.llm_model,
        embedding_model=settings.embedding_model,
        indexed_objects=pipeline.indexed_objects(),
    )
