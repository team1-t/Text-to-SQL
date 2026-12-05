package ru.team1.text2sql.catalog.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AdminSourcesApi;

/**
 * Источники данных и домены (расширенный MVP). Операции пока возвращают 501.
 */
@RestController
class SourceAdminController implements AdminSourcesApi {}
