package ru.team1.text2sql.identity.api;

public interface CurrentUserProvider {

    /**
     * Текущий сотрудник. Вызывается только из обработчиков запросов, прошедших аутентификацию.
     *
     * @throws IllegalStateException если запрос не аутентифицирован
     */
    AuthenticatedUser require();
}
