"""Клиент языковой модели через OpenAI-совместимый API."""

import json
import time
from dataclasses import dataclass

import httpx
import openai
from pydantic import BaseModel, ValidationError

from text2sql_ai.config import Settings
from text2sql_ai.contract.models import Usage
from text2sql_ai.errors import ServiceError


class LlmUnavailable(ServiceError):
    def __init__(self, detail: str | None = None) -> None:
        super().__init__(503, "LLM_UNAVAILABLE", "Языковая модель недоступна", detail)


class LlmTimeout(ServiceError):
    def __init__(self) -> None:
        super().__init__(503, "LLM_TIMEOUT", "Языковая модель не ответила вовремя")


class InvalidLlmOutput(ServiceError):
    def __init__(self, detail: str | None = None) -> None:
        super().__init__(502, "INVALID_LLM_OUTPUT", "Ответ языковой модели не удалось разобрать", detail)


@dataclass(frozen=True)
class LlmResult[T: BaseModel]:
    value: T
    usage: Usage


class LlmClient:
    """Запрашивает у модели JSON и проверяет его по схеме Pydantic."""

    def __init__(self, settings: Settings, http_client: httpx.AsyncClient | None = None) -> None:
        if not settings.llm_configured:
            raise LlmUnavailable("Языковая модель не настроена: задайте LLM_BASE_URL и LLM_MODEL")
        self._model = settings.llm_model or ""
        self._json_mode = settings.llm_json_mode
        self._client = openai.AsyncOpenAI(
            base_url=settings.llm_base_url,
            api_key=settings.llm_api_key.get_secret_value() if settings.llm_api_key else "not-set",
            timeout=settings.llm_timeout_seconds,
            max_retries=settings.llm_max_retries,
            http_client=http_client,
        )

    async def complete_json[T: BaseModel](self, system: str, user: str, schema: type[T]) -> LlmResult[T]:
        started = time.monotonic()
        try:
            response = await self._client.chat.completions.create(
                model=self._model,
                messages=[{"role": "system", "content": system}, {"role": "user", "content": user}],
                temperature=0,
                response_format={"type": "json_object"} if self._json_mode else openai.NOT_GIVEN,
            )
        except openai.APITimeoutError as exc:
            raise LlmTimeout() from exc
        except openai.APIConnectionError as exc:
            raise LlmUnavailable("Нет соединения с языковой моделью") from exc
        except openai.APIStatusError as exc:
            raise LlmUnavailable(f"Языковая модель вернула статус {exc.status_code}") from exc

        content = response.choices[0].message.content if response.choices else None
        if not content:
            raise InvalidLlmOutput("Пустой ответ модели")
        try:
            value = schema.model_validate_json(_strip_code_fence(content))
        except (ValidationError, json.JSONDecodeError) as exc:
            raise InvalidLlmOutput("Ответ не соответствует ожидаемой схеме") from exc

        usage = response.usage
        return LlmResult(
            value=value,
            usage=Usage(
                model=response.model or self._model,
                tokens_in=usage.prompt_tokens if usage else 0,
                tokens_out=usage.completion_tokens if usage else 0,
                duration_ms=int((time.monotonic() - started) * 1000),
            ),
        )


def _strip_code_fence(content: str) -> str:
    """Убирает обрамление ```json … ```, которое добавляют некоторые модели."""
    text = content.strip()
    if text.startswith("```"):
        text = text.split("\n", 1)[1] if "\n" in text else ""
        if text.rstrip().endswith("```"):
            text = text.rstrip()[:-3]
    return text.strip()
