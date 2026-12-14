package ru.team1.text2sql.audit.api;

/** Типы событий аудита; совпадают со схемой {@code AuditEventType} контракта. */
public enum AuditEventType {
    LOGIN("login"),
    QUESTION_ASKED("question_asked"),
    SQL_EXECUTED("sql_executed"),
    ACCESS_DENIED("access_denied"),
    EXPORT_DOWNLOADED("export_downloaded"),
    POLICY_CHANGED("policy_changed"),
    GRANT_CHANGED("grant_changed"),
    USER_BLOCKED("user_blocked"),
    METADATA_CHANGED("metadata_changed");

    private final String value;

    AuditEventType(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
