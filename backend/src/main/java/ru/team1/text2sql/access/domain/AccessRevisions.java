package ru.team1.text2sql.access.domain;

import java.util.UUID;

/**
 * Ревизия прав: увеличивается при изменении политик, разрешений, блокировок и уровней конфиденциальности.
 */
public interface AccessRevisions {

    long increment(Reason reason, UUID changedBy);

    enum Reason {
        POLICY, GRANT, BLOCK, SENSITIVITY
    }
}
