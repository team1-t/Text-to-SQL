package ru.team1.text2sql.orchestrator.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface ActiveRuns {

    /** Незавершённые запуски по диалогам: идентификатор диалога → идентификатор запуска. */
    Map<UUID, UUID> activeRunsByChat(Collection<UUID> chatIds);
}
