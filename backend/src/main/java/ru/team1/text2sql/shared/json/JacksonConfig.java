package ru.team1.text2sql.shared.json;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.team1.contract.backend.model.AccessGrantPage;
import ru.team1.contract.backend.model.AccessRequestPage;
import ru.team1.contract.backend.model.AuditEvent;
import ru.team1.contract.backend.model.AuditEventPage;
import ru.team1.contract.backend.model.Chat;
import ru.team1.contract.backend.model.ChatPage;
import ru.team1.contract.backend.model.GlossaryTermPage;
import ru.team1.contract.backend.model.Interpretation;
import ru.team1.contract.backend.model.Message;
import ru.team1.contract.backend.model.MessagePage;
import ru.team1.contract.backend.model.Run;
import ru.team1.contract.backend.model.SavedQueryPage;
import ru.team1.contract.backend.model.TablePage;
import ru.team1.contract.backend.model.UserPage;
import ru.team1.contract.backend.model.VerifiedQueryPage;

@Configuration(proxyBeanMethods = false)
class JacksonConfig {

    /** Классы DTO, в которых есть поля с допустимым значением null; при изменении контракта список обновляется. */
    static final List<Class<?>> NULLABLE_FIELD_HOLDERS = List.of(
            ChatPage.class, MessagePage.class, TablePage.class, AccessRequestPage.class, AuditEventPage.class,
            SavedQueryPage.class, AccessGrantPage.class, UserPage.class, GlossaryTermPage.class,
            VerifiedQueryPage.class,
            Chat.class, Run.class, Message.class, AuditEvent.class, Interpretation.class);

    @Bean
    Jackson2ObjectMapperBuilderCustomizer contractSerialization() {
        return builder -> {
            builder.serializationInclusion(JsonInclude.Include.NON_NULL);
            NULLABLE_FIELD_HOLDERS.forEach(type -> builder.mixIn(type, NullableContractFields.class));
        };
    }
}
