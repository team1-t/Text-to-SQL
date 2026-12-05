"""Проверка сервисного токена backend."""

import secrets
from typing import Annotated

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from text2sql_ai.config import Settings, get_settings
from text2sql_ai.errors import ServiceError

_bearer = HTTPBearer(auto_error=False, scheme_name="serviceToken")


def require_service_token(
    credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(_bearer)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> None:
    expected = settings.ai_service_token.get_secret_value() if settings.ai_service_token else ""
    provided = credentials.credentials if credentials else ""
    # Без настроенного токена сервис отклоняет все вызовы, кроме проверки готовности.
    if not expected or not secrets.compare_digest(provided.encode(), expected.encode()):
        raise ServiceError(401, "UNAUTHORIZED", "Сервисный токен отсутствует или неверен")
