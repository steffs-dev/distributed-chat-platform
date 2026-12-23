package ru.otus.java.advanced.graduation.chatapi.controller.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;

/**
 * REST-контроллер чата: история сообщений и их удаление.
 *
 * <p>Базовый путь — {@code /api/v1}. Доступ к истории проверяется по участию
 * в чате ({@link ParticipantChecker}); удаление разрешено автору сообщения
 * и администратору
 */
@RestController
@RequestMapping("/api/v1")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatController {

    ParticipantChecker checker;
    TextTemplate textTemplate;
    MessageService messageService;
    UserManagementFacade userManagementFacade;

    /**
     * История сообщений чата.
     *
     * <p>Доступ разрешён только участникам чата. Порядок — от старых к новым,
     * чтобы клиент получил ленту без дополнительной сортировки.</p>
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param id     идентификатор чата
     * @param limit  запрошенное число сообщений; зажимается в диапазон [1, HISTORY_LIMIT]
     * @return сообщения чата с вложениями и цитатами
     * @throws AccessDeniedException если вызывающий не участник чата
     */
    @GetMapping("/conversations/{id}/messages")
    public List<MessageDto> history(@CurrentUserId String userId,
                                    @PathVariable String id,
                                    @RequestParam(defaultValue =
                                            AppConstants.Defaults.HISTORY_LIMIT) int limit) {
        if (!checker.isParticipant(id, userId)) {
            throw new AccessDeniedException(textTemplate.format("exception.chat.access"));
        }
        int safeLimit = Math.max(1, Math.min(limit, AppConstants.Defaults.HISTORY_LIMIT_INT));
        return messageService.history(id, safeLimit);
    }

    /**
     * Удаляет сообщение.
     *
     * <p>Удаление мягкое (пометка {@code deleted}), выполняется в {@link MessageService}:
     * доступно автору сообщения или администратору. Здесь только вычисляется
     * признак администратора для вызывающего.
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param id     идентификатор удаляемого сообщения
     * @return 204 No Content при успехе, тело отсутствует
     * @throws IllegalArgumentException если сообщение не найдено
     * @throws AccessDeniedException    если вызывающий не автор сообщения и не администратор
     */
    @DeleteMapping("/messages/{id}")
    public ResponseEntity<Void> deleteMessage(@CurrentUserId String userId,
                                              @PathVariable String id) {
        boolean isAdmin = userManagementFacade.isAdmin(userId);
        messageService.deleteMessage(id, userId, isAdmin);
        return ResponseEntity.noContent().build();
    }
}
