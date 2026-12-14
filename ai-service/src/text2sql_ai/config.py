"""Настройки сервиса из переменных окружения."""

from functools import lru_cache
from typing import Any

from pydantic import SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    # Локальная разработка: .env в корне репозитория; переменные окружения имеют приоритет.
    model_config = SettingsConfigDict(env_file=("../.env", ".env"), env_file_encoding="utf-8", extra="ignore")

    # Сервисный токен, которым backend подписывает вызовы. На стенде передаётся через Docker secret.
    ai_service_token: SecretStr | None = None

    # Языковая модель через OpenAI-совместимый API. Для локальной модели меняются только эти значения.
    llm_base_url: str | None = None
    llm_api_key: SecretStr | None = None
    llm_model: str | None = None
    llm_timeout_seconds: float = 20.0
    llm_max_retries: int = 1
    # Режим JSON-ответа (response_format=json_object); отключается для моделей, которые его не поддерживают.
    llm_json_mode: bool = True

    embedding_model: str | None = None

    @field_validator("*", mode="before")
    @classmethod
    def empty_to_none(cls, value: Any) -> Any:
        # Пустые значения из .env (LLM_MODEL=) считаются незаданными.
        return None if value == "" else value

    @property
    def llm_configured(self) -> bool:
        return bool(self.llm_base_url and self.llm_model)


@lru_cache
def get_settings() -> Settings:
    return Settings()
