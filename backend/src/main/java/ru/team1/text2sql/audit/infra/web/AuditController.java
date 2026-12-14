package ru.team1.text2sql.audit.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AdminAuditApi;

/**
 * Журнал аудита и аналитика использования. Операции пока возвращают 501.
 */
@RestController
class AuditController implements AdminAuditApi {}
