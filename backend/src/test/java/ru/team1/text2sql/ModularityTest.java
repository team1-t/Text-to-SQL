package ru.team1.text2sql;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Модули обращаются друг к другу только через пакеты {@code api}; циклических зависимостей нет.
 */
class ModularityTest {

    @Test
    void modulesRespectBoundaries() {
        ApplicationModules.of(Text2SqlApplication.class).verify();
    }
}
