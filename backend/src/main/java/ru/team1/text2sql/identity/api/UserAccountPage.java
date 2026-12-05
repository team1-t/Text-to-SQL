package ru.team1.text2sql.identity.api;

import java.util.List;

/** Страница сотрудников; {@code nextCursor} равен null на последней странице. */
public record UserAccountPage(List<UserAccount> items, String nextCursor) {}
