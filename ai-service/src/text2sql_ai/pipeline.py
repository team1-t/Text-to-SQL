"""Этапы обработки вопроса. Реализация добавляется по мере работы над качеством; сейчас операции возвращают 501."""

from text2sql_ai.contract.models import (
    AnalyzeRequest,
    AnalyzeResponse,
    GenerateRequest,
    IndexRequest,
    IndexResponse,
    RepairRequest,
    SqlResponse,
)
from text2sql_ai.errors import NotImplementedOperation


class Pipeline:
    async def analyze(self, request: AnalyzeRequest) -> AnalyzeResponse:
        raise NotImplementedOperation("analyze")

    async def generate(self, request: GenerateRequest) -> SqlResponse:
        raise NotImplementedOperation("generate")

    async def repair(self, request: RepairRequest) -> SqlResponse:
        raise NotImplementedOperation("repair")

    async def index(self, request: IndexRequest) -> IndexResponse:
        raise NotImplementedOperation("index")

    def indexed_objects(self) -> int:
        return 0


_pipeline = Pipeline()


def get_pipeline() -> Pipeline:
    return _pipeline
