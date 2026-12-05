package ru.team1.text2sql.chat.infra.web;

import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.team1.contract.backend.api.ChatsApi;
import ru.team1.contract.backend.model.Chat;
import ru.team1.contract.backend.model.ChatPage;
import ru.team1.contract.backend.model.CreateChatRequest;
import ru.team1.contract.backend.model.UpdateChatRequest;
import ru.team1.text2sql.chat.domain.ChatService;
import ru.team1.text2sql.identity.api.CurrentUserProvider;

/**
 * Диалоги. Операции с сообщениями ({@code askQuestion}, {@code listMessages}) пока возвращают 501 из интерфейса,
 * сгенерированного по контракту.
 */
@RestController
class ChatController implements ChatsApi {

    private final ChatService chats;
    private final CurrentUserProvider currentUser;

    ChatController(ChatService chats, CurrentUserProvider currentUser) {
        this.chats = chats;
        this.currentUser = currentUser;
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

    private static Chat toDto(ChatService.ChatView chat) {
        return new Chat()
                .id(chat.id())
                .title(chat.title())
                .createdAt(chat.createdAt().atOffset(ZoneOffset.UTC))
                .updatedAt(chat.updatedAt().atOffset(ZoneOffset.UTC))
                .activeRunId(chat.activeRunId());
    }
}
