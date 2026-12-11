package ru.team1.text2sql.orchestrator.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.RunsApi;

/**
 * Запуски, события SSE и результаты. Все операции пока возвращают 501 из интерфейса, сгенерированного по контракту.
 */
@RestController
class RunController implements RunsApi {}
