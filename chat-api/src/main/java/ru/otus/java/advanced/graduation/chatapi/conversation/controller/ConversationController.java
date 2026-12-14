package ru.otus.java.advanced.graduation.chatapi.conversation.controller;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.UserConversationFacade;
import ru.otus.java.advanced.graduation.chatapi.conversation.dto.CreateGroupChatRequest;
import ru.otus.java.advanced.graduation.chatapi.conversation.dto.CreatePrivateChatRequest;
import ru.otus.java.advanced.graduation.chatapi.conversation.service.ConversationService;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.ConversationSummary;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;

import java.util.List;

/**
 * REST-контроллер чатов текущего пользователя.
 *
 * <p>Базовый путь — {@code /api/v1/conversations}: список своих бесед, открытие
 * или создание личного чата с собеседником и создание группового чата.
 * Идентификатор вызывающего извлекается из JWT ({@link CurrentUserId}).
 */
@RestController
@RequestMapping("/api/v1/conversations")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ConversationController {

    UserConversationFacade userConversationFacade;
    ConversationService conversationService;

    /**
     * Возвращает список бесед текущего пользователя.
     *
     * <p>Для личных чатов отображаемое имя — никнейм собеседника.
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @return список бесед пользователя (пустой, если бесед ещё нет)
     */
    @GetMapping
    public List<ConversationSummary> getUserConversations(@CurrentUserId String userId) {
        return userConversationFacade.getConversationsForUser(userId);
    }

    /**
     * Открывает личный чат с собеседником, создавая его при необходимости.
     *
     * <p>Если личный чат между двумя пользователями уже существует,
     * возвращается он, а не дубликат.
     *
     * @param userId  идентификатор инициатора, извлекается из JWT
     * @param request тело запроса: {@code targetUserId} — идентификатор собеседника
     *                (не должен быть пустым, иначе 400 по {@code @Valid})
     * @return краткое представление личного чата: существующего или только что созданного
     */
    @PostMapping("/private")
    public ConversationSummary createPrivateChat(
            @CurrentUserId String userId,
            @Valid @RequestBody CreatePrivateChatRequest request) {
        return conversationService.getConversationsForUser(userId, request.targetUserId());
    }

    /**
     * Создаёт групповой чат.
     *
     * <p>Создатель добавляется в чат автоматически; он исключается из
     * {@code participantIds}. Остальные участники уведомляются
     * о новой беседе.
     *
     * @param creatorId идентификатор создателя, извлекается из JWT
     * @param request   тело запроса: {@code groupName} — название группы
     *                  (не пустое и не длиннее 255 символов), {@code participantIds} —
     *                  непустой список идентификаторов участников без пустых значений;
     *                  нарушения {@code @Valid} дают 400
     * @return 200 OK с кратким представлением созданного группового чата
     */
    @PostMapping("/group")
    public ResponseEntity<ConversationSummary> createGroupChat(
            @CurrentUserId String creatorId,
            @Valid @RequestBody CreateGroupChatRequest request) {

        ConversationSummary groupChat = conversationService.createGroupChat(
                creatorId, request.groupName(), request.participantIds());

        return ResponseEntity.ok(groupChat);
    }
}


