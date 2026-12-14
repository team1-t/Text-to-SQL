package ru.team1.text2sql.chat.infra.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import io.swagger.v3.oas.annotations.Operation;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.ChatsApi;
import ru.team1.contract.backend.model.AskQuestionRequest;
import ru.team1.contract.backend.model.Block;
import ru.team1.contract.backend.model.Chat;
import ru.team1.contract.backend.model.ChatPage;
import ru.team1.contract.backend.model.CreateChatRequest;
import ru.team1.contract.backend.model.Message;
import ru.team1.contract.backend.model.MessagePage;
import ru.team1.contract.backend.model.RunAccepted;
import ru.team1.contract.backend.model.UpdateChatRequest;
import ru.team1.text2sql.chat.domain.ChatService;
import ru.team1.text2sql.chat.domain.MessageStore;
import ru.team1.text2sql.identity.api.CurrentUserProvider;

/**
 * Диалоги и история сообщений. Создание запуска обработки вопроса остаётся за оркестратором.
 */
@RestController
class ChatController implements ChatsApi {

    private final ChatService chats;
    private final CurrentUserProvider currentUser;
    private final ObjectReader messageBlocks;

    ChatController(ChatService chats, CurrentUserProvider currentUser, ObjectMapper objectMapper) {
        this.chats = chats;
        this.currentUser = currentUser;
        this.messageBlocks = objectMapper.readerForListOf(Block.class);
    }

    @Override
    public ResponseEntity<Chat> createChat(@RequestBody(required = false) CreateChatRequest request) {
        String title = request == null ? null : request.getTitle();
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(chats.create(currentUser.require().id(), title)));
    }

    @Override
    public ResponseEntity<Chat> getChat(UUID chatId) {
        return ResponseEntity.ok(toDto(chats.get(currentUser.require().id(), chatId)));
    }

    @Override
    public ResponseEntity<ChatPage> listChats(Integer limit, String cursor) {
        ChatService.ChatSlice slice = chats.list(currentUser.require().id(), limit == null ? 20 : limit, cursor);
        return ResponseEntity.ok(new ChatPage()
                .items(slice.items().stream().map(ChatController::toDto).toList())
                .nextCursor(slice.nextCursor()));
    }

    @Override
    public ResponseEntity<Chat> renameChat(UUID chatId, UpdateChatRequest request) {
        return ResponseEntity.ok(toDto(chats.rename(currentUser.require().id(), chatId, request.getTitle())));
    }

    @Override
    public ResponseEntity<Void> deleteChat(UUID chatId) {
        chats.delete(currentUser.require().id(), chatId);
        return ResponseEntity.noContent().build();
    }

    @Override
    @Operation(summary = "Получить историю диалога",
            description = "Возвращает сообщения диалога от старых к новым. Чужой или отсутствующий диалог возвращает 404.")
    public ResponseEntity<MessagePage> listMessages(UUID chatId, Integer limit, String cursor) {
        ChatService.MessageSlice page = chats.history(currentUser.require().id(), chatId, limit == null ? 20 : limit, cursor);
        return ResponseEntity.ok(new MessagePage()
                .items(page.items().stream().map(this::toMessage).toList())
                .nextCursor(page.nextCursor()));
    }

    @Override
    @Operation(summary = "Задать вопрос в диалоге",
            description = "Проверяет владельца диалога перед запуском обработки вопроса.")
    public ResponseEntity<RunAccepted> askQuestion(UUID idempotencyKey, UUID chatId, AskQuestionRequest request) {
        chats.checkOwner(currentUser.require().id(), chatId);
        return ChatsApi.super.askQuestion(idempotencyKey, chatId, request);
    }

    private Message toMessage(MessageStore.Message row) {
        try {
            return new Message()
                    .id(row.id())
                    .chatId(row.chatId())
                    .role(Message.RoleEnum.fromValue(row.role()))
                    .runId(row.runId())
                    .blocks(messageBlocks.readValue(row.blocks()))
                    .createdAt(row.createdAt().atOffset(ZoneOffset.UTC));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось прочитать блоки сообщения");
        }
    }

    private static Chat toDto(ChatService.ChatView chat) {
        return new Chat()
                .id(chat.id())
                .title(chat.title())
                .createdAt(chat.createdAt().atOffset(ZoneOffset.UTC))
                .updatedAt(chat.updatedAt().atOffset(ZoneOffset.UTC))
                .activeRunId(chat.activeRunId());
    }
}
