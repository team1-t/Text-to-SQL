package ru.team1.text2sql.shared.json;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import ru.team1.contract.backend.model.ChatPage;
import ru.team1.contract.backend.model.CurrentUser;
import ru.team1.contract.backend.model.Role;

class ContractSerializationTest {

    private final ObjectMapper mapper = mapper();

    @Test
    void nullableFieldIsSentAsNull() throws Exception {
        String json = mapper.writeValueAsString(new ChatPage().items(List.of()).nextCursor(null));
        assertThat(json).isEqualTo("{\"items\":[],\"nextCursor\":null}");
    }

    @Test
    void optionalFieldWithoutValueIsOmitted() throws Exception {
        String json = mapper.writeValueAsString(
                new CurrentUser().login("ivanov").fullName("Иванов").roles(List.of(Role.EMPLOYEE)));
        assertThat(json).doesNotContain("department").doesNotContain("grade");
    }

    private static ObjectMapper mapper() {
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new JacksonConfig().contractSerialization().customize(builder);
        return builder.build();
    }
}
