package ru.team1.text2sql.shared.json;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Поля, которые в контракте объявлены как {@code [тип, 'null']}: они передаются всегда, в том числе со значением null.
 * Остальные необязательные поля без значения не передаются.
 */
abstract class NullableContractFields {

    @JsonInclude(JsonInclude.Include.ALWAYS)
    abstract Object getNextCursor();

    @JsonInclude(JsonInclude.Include.ALWAYS)
    abstract Object getActiveRunId();

    @JsonInclude(JsonInclude.Include.ALWAYS)
    abstract Object getFinishedAt();

    @JsonInclude(JsonInclude.Include.ALWAYS)
    abstract Object getRunId();

    @JsonInclude(JsonInclude.Include.ALWAYS)
    abstract Object getPeriod();
}
