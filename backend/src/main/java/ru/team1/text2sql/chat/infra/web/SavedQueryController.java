package ru.team1.text2sql.chat.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.SavedQueriesApi;

/**
 * Сохранённые запросы (расширенный MVP). Операции пока возвращают 501.
 */
@RestController
class SavedQueryController implements SavedQueriesApi {}
