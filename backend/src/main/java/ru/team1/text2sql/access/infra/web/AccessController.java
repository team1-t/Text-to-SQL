package ru.team1.text2sql.access.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AccessRequestsApi;

/**
 * Заявки на временный доступ (расширенный MVP). Операции пока возвращают 501.
 */
@RestController
class AccessRequestController implements AccessRequestsApi {}
