package ru.team1.text2sql.audit.api;

public interface AuditLog {

    /** Записывает событие в той же транзакции, что и изменение, к которому оно относится. */
    void record(AuditEntry entry);
}
