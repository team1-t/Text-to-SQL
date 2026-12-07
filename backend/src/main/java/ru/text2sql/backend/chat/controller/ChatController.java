package ru.text2sql.backend.chat.controller;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.text2sql.backend.chat.dto.ChatMessageResponse;
import ru.text2sql.backend.chat.dto.ChatResponse;
import ru.text2sql.backend.chat.dto.CreateChatRequest;
import ru.text2sql.backend.chat.service.ChatService;
import ru.text2sql.backend.identity.api.CurrentUser;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chats")
class ChatController {
    private final ChatService chats;

    ChatController(ChatService chats) {
        this.chats = chats;
    }

    @PostMapping
    @Operation(summary = "Создать чат",
            description = "Создаёт новый чат для текущего пользователя. Если название не указано, присваивает название «Новый чат».")
    @ResponseStatus(HttpStatus.CREATED)
    ChatResponse create(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser user,
                        @Valid @RequestBody(required = false) CreateChatRequest request) {
        return chats.create(user.id(), request == null ? null : request.title());
    }

    @GetMapping
    @Operation(summary = "Получить список своих чатов",
            description = "Возвращает только чаты текущего пользователя, начиная с последних обновлённых.")
    List<ChatResponse> list(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser user) {
        return chats.list(user.id());
    }

    @GetMapping("/{chatId}/messages")
    @Operation(summary = "Получить историю чата",
            description = "Возвращает сообщения чата в хронологическом порядке. Для чужого или отсутствующего чата возвращает 404.")
    List<ChatMessageResponse> history(@RequestAttribute(CurrentUser.REQUEST_ATTRIBUTE) CurrentUser user,
                                      @PathVariable UUID chatId) {
        return chats.history(user.id(), chatId);
    }
}
