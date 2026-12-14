package ru.team1.text2sql.shared.error;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import ru.team1.contract.backend.model.ErrorCode;

/**
 * Построение ответов об ошибках по RFC 9457 с полем {@code code}.
 */
public final class Problems {

    private static final Map<ErrorCode, String> TITLES = Map.of(
            ErrorCode.UNAUTHENTICATED, "Требуется аутентификация",
            ErrorCode.USER_BLOCKED, "Доступ заблокирован",
            ErrorCode.FORBIDDEN, "Недостаточно прав",
            ErrorCode.NOT_FOUND, "Ресурс не найден",
            ErrorCode.VALIDATION_FAILED, "Ошибка валидации",
            ErrorCode.INTERNAL_ERROR, "Внутренняя ошибка");

    private Problems() {}

    public static ProblemDetail of(HttpStatus status, ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(URI.create("/errors/" + code.getValue().toLowerCase(Locale.ROOT).replace('_', '-')));
        problem.setTitle(TITLES.getOrDefault(code, status.getReasonPhrase()));
        problem.setDetail(detail);
        problem.setProperty("code", code.getValue());
        return problem;
    }

    public static ProblemDetail of(ApiException exception) {
        ProblemDetail problem = of(exception.status(), exception.code(), exception.getMessage());
        withErrors(problem, exception.errors());
        return problem;
    }

    public static ProblemDetail validation(List<ApiException.FieldError> errors) {
        ProblemDetail problem = of(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.VALIDATION_FAILED, "Запрос не прошёл проверку");
        withErrors(problem, errors);
        return problem;
    }

    private static void withErrors(ProblemDetail problem, List<ApiException.FieldError> errors) {
        if (!errors.isEmpty()) {
            problem.setProperty(
                    "errors",
                    errors.stream().map(e -> Map.of("field", e.field(), "message", e.message())).toList());
        }
    }
}
