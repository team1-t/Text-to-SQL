"""Ошибки в формате Problem Details (RFC 9457) с кодами из контракта."""

from typing import Literal

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException

ProblemCode = Literal[
    "UNAUTHORIZED",
    "VALIDATION_FAILED",
    "LLM_UNAVAILABLE",
    "LLM_TIMEOUT",
    "INVALID_LLM_OUTPUT",
    "INDEX_NOT_READY",
    "INTERNAL_ERROR",
]

PROBLEM_JSON = "application/problem+json"


class ServiceError(Exception):
    """Ошибка, которая возвращается backend с машинным кодом."""

    def __init__(self, status: int, code: ProblemCode, title: str, detail: str | None = None) -> None:
        super().__init__(detail or title)
        self.status = status
        self.code = code
        self.title = title
        self.detail = detail


class NotImplementedOperation(ServiceError):
    def __init__(self, operation: str) -> None:
        super().__init__(501, "INTERNAL_ERROR", "Операция ещё не реализована", f"Операция {operation} не реализована")


def problem(status: int, code: ProblemCode, title: str, detail: str | None = None, **extra: object) -> JSONResponse:
    body: dict[str, object] = {
        "type": "/errors/" + code.lower().replace("_", "-"),
        "title": title,
        "status": status,
        "code": code,
    }
    if detail:
        body["detail"] = detail
    body.update(extra)
    headers = {"WWW-Authenticate": "Bearer"} if status == 401 else None
    return JSONResponse(body, status_code=status, media_type=PROBLEM_JSON, headers=headers)


def install_handlers(app: FastAPI) -> None:
    @app.exception_handler(ServiceError)
    async def service_error(_: Request, exc: ServiceError) -> JSONResponse:
        return problem(exc.status, exc.code, exc.title, exc.detail)

    @app.exception_handler(RequestValidationError)
    async def validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
        # Значения полей в ответ не включаются: в запросе может быть текст вопроса.
        errors = [
            {"field": ".".join(str(part) for part in err["loc"] if part != "body"), "message": err["msg"]}
            for err in exc.errors()
        ]
        return problem(422, "VALIDATION_FAILED", "Ошибка валидации", "Запрос не прошёл проверку", errors=errors)

    @app.exception_handler(StarletteHTTPException)
    async def http_error(_: Request, exc: StarletteHTTPException) -> JSONResponse:
        code: ProblemCode = "UNAUTHORIZED" if exc.status_code == 401 else "INTERNAL_ERROR"
        return problem(exc.status_code, code, str(exc.detail))

    @app.exception_handler(Exception)
    async def unexpected_error(_: Request, exc: Exception) -> JSONResponse:
        return problem(500, "INTERNAL_ERROR", "Внутренняя ошибка")
