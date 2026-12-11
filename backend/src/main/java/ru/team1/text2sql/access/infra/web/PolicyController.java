package ru.team1.text2sql.access.infra.web;

import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.AdminPoliciesApi;

/**
 * Политики доступа (расширенный MVP). Операции пока возвращают 501.
 */
@RestController
class PolicyController implements AdminPoliciesApi {}
