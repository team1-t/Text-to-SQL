package ru.team1.text2sql.chat.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.DashboardsApi;

/**
 * Дашборды из сохранённых запросов (расширенный MVP). Операции пока возвращают 501.
 */
@RestController
class DashboardController implements DashboardsApi {}
