import httpx
import pytest
from pydantic import BaseModel

from text2sql_ai.config import Settings
from text2sql_ai.llm import InvalidLlmOutput, LlmClient, LlmTimeout, LlmUnavailable


class Answer(BaseModel):
    sql: str


def settings() -> Settings:
    return Settings(
        _env_file=None,
        llm_base_url="http://llm.test/v1",
        llm_api_key="test-key",
        llm_model="test-model",
        llm_max_retries=0,
    )


def completion(content: str) -> dict:
    return {
        "id": "cmpl-1",
        "object": "chat.completion",
        "created": 0,
        "model": "test-model",
        "choices": [{"index": 0, "finish_reason": "stop", "message": {"role": "assistant", "content": content}}],
        "usage": {"prompt_tokens": 120, "completion_tokens": 30, "total_tokens": 150},
    }


def client_with(handler) -> LlmClient:
    return LlmClient(settings(), http_client=httpx.AsyncClient(transport=httpx.MockTransport(handler)))


@pytest.mark.anyio
async def test_parses_json_answer_and_usage() -> None:
    requests: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        requests.append(request)
        return httpx.Response(200, json=completion('```json\n{"sql": "SELECT 1"}\n```'))

    result = await client_with(handler).complete_json("system", "user", Answer)

    assert result.value.sql == "SELECT 1"
    assert result.usage.tokens_in == 120
    assert result.usage.tokens_out == 30
    assert requests[0].headers["authorization"] == "Bearer test-key"


@pytest.mark.anyio
async def test_invalid_answer_raises_invalid_output() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(200, json=completion("не JSON"))

    with pytest.raises(InvalidLlmOutput):
        await client_with(handler).complete_json("system", "user", Answer)


@pytest.mark.anyio
async def test_server_error_raises_unavailable() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(503, json={"error": {"message": "overloaded"}})

    with pytest.raises(LlmUnavailable):
        await client_with(handler).complete_json("system", "user", Answer)


@pytest.mark.anyio
async def test_timeout_raises_llm_timeout() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ReadTimeout("timeout", request=request)

    with pytest.raises(LlmTimeout):
        await client_with(handler).complete_json("system", "user", Answer)


def test_missing_configuration_raises_unavailable() -> None:
    with pytest.raises(LlmUnavailable):
        LlmClient(Settings(_env_file=None))
