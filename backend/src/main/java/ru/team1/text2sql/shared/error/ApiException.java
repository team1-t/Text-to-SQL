package ru.team1.text2sql.shared.error;

import java.util.List;
import org.springframework.http.HttpStatus;
import ru.team1.contract.backend.model.ErrorCode;

/**
 * Ошибка, которая возвращается клиенту в формате Problem Details с машинным кодом из контракта.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode code;
    private final List<FieldError> errors;

    public ApiException(HttpStatus status, ErrorCode code, String detail) {
        this(status, code, detail, List.of());
    }

    public ApiException(HttpStatus status, ErrorCode code, String detail, List<FieldError> errors) {
        super(detail);
        this.status = status;
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    public static ApiException notFound(String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, detail);
    }

    public static ApiException validation(String field, String message) {
        return new ApiException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                ErrorCode.VALIDATION_FAILED,
                "Запрос не прошёл проверку",
                List.of(new FieldError(field, message)));
    }

    public HttpStatus status() {
        return status;
    }

    public ErrorCode code() {
        return code;
    }

    public List<FieldError> errors() {
        return errors;
    }

    public record FieldError(String field, String message) {}
}
