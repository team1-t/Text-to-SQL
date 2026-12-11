package ru.team1.text2sql.chat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import ru.team1.text2sql.IntegrationTest;

class ChatApiTest extends IntegrationTest {

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    JdbcClient jdbc;

    @Test
    void createsAndReadsOwnChat() throws Exception {
        String id = createChat("ivanov", "{\"title\":\"  Численность IT  \"}");

        mvc.perform(get("/api/v1/chats/{id}", id).with(token("ivanov")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Численность IT"))
                .andExpect(jsonPath("$.activeRunId").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void usesDefaultTitleWithoutBody() throws Exception {
        mvc.perform(post("/api/v1/chats").with(token("ivanov")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Новый диалог"));
    }

    @Test
    void renamesOwnChat() throws Exception {
        String id = createChat("renamer", "{}");

        mvc.perform(patch("/api/v1/chats/{id}", id)
                        .with(token("renamer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  Текучесть по отделам  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Текучесть по отделам"));
        mvc.perform(patch("/api/v1/chats/{id}", id)
                        .with(token("renamer"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        mvc.perform(patch("/api/v1/chats/{id}", id)
                        .with(token("stranger"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Чужой\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void hidesChatsOfOtherUsers() throws Exception {
        String id = createChat("owner", "{}");

        mvc.perform(get("/api/v1/chats/{id}", id).with(token("stranger")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/api/v1/chats/{id}", id).with(token("stranger"))).andExpect(status().isNotFound());
    }

    @Test
    void pagesChatsWithCursor() throws Exception {
        for (int i = 0; i < 3; i++) {
            createChat("pager", "{\"title\":\"Диалог " + i + "\"}");
        }

        JsonNode first = read(mvc.perform(get("/api/v1/chats").param("limit", "2").with(token("pager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Диалог 2"))
                .andReturn().getResponse().getContentAsString());

        mvc.perform(get("/api/v1/chats")
                        .param("limit", "2")
                        .param("cursor", first.get("nextCursor").asText())
                        .with(token("pager")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Диалог 0"))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasKey("nextCursor")))
                .andExpect(jsonPath("$.nextCursor").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void deletesOwnChat() throws Exception {
        String id = createChat("deleter", "{}");

        mvc.perform(delete("/api/v1/chats/{id}", id).with(token("deleter"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/chats/{id}", id).with(token("deleter"))).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidInputWith422() throws Exception {
        mvc.perform(post("/api/v1/chats")
                        .with(token("ivanov"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + "x".repeat(121) + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("title"));

        mvc.perform(get("/api/v1/chats").param("limit", "101").with(token("ivanov")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(get("/api/v1/chats").param("cursor", "not-a-cursor").with(token("ivanov")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("cursor"));
    }

    @Test
    void requiresIdempotencyKeyForQuestions() throws Exception {
        String id = createChat("asker", "{}");

        mvc.perform(post("/api/v1/chats/{id}/messages", id)
                        .with(token("asker"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Сколько сотрудников в IT?\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("Idempotency-Key"));
    }

    @Test
    void pagesMessageHistoryForTheOwnerAndHidesItFromOtherUsers() throws Exception {
        String chatId = createChat("history-owner", "{}");
        addMessage(chatId, "Первое", OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        addMessage(chatId, "Второе", OffsetDateTime.parse("2026-01-01T10:01:00Z"));

        JsonNode first = read(mvc.perform(get("/api/v1/chats/{id}/messages", chatId)
                        .param("limit", "1").with(token("history-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].blocks[0].text").value("Первое"))
                .andReturn().getResponse().getContentAsString());
        mvc.perform(get("/api/v1/chats/{id}/messages", chatId)
                        .param("limit", "1").param("cursor", first.get("nextCursor").asText())
                        .with(token("history-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].blocks[0].text").value("Второе"))
                .andExpect(jsonPath("$.nextCursor").value(org.hamcrest.Matchers.nullValue()));
        mvc.perform(get("/api/v1/chats/{id}/messages", chatId).with(token("stranger", "security_admin")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/chats/{id}/messages", UUID.randomUUID()).with(token("history-owner")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void checksQuestionChatOwnershipBeforeOrchestration() throws Exception {
        String chatId = createChat("question-owner", "{}");
        mvc.perform(post("/api/v1/chats/{id}/messages", chatId)
                        .with(token("stranger"))
                        .header("Idempotency-Key", UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Сколько сотрудников в IT?\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private void addMessage(String chatId, String text, OffsetDateTime time) {
        var blocks = objectMapper.createArrayNode();
        blocks.addObject().put("type", "text").put("text", text);
        jdbc.sql("""
                INSERT INTO app.message (id, chat_id, role, blocks, created_at)
                VALUES (:id, :chatId, 'user', CAST(:blocks AS jsonb), :createdAt)
                """)
                .param("id", UUID.randomUUID())
                .param("chatId", UUID.fromString(chatId))
                .param("blocks", blocks.toString())
                .param("createdAt", time)
                .update();
    }

    private String createChat(String login, String body) throws Exception {
        String response = mvc.perform(post("/api/v1/chats")
                        .with(token(login))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return read(response).get("id").asText();
    }

    private JsonNode read(String json) throws Exception {
        return objectMapper.readTree(json);
    }
}
