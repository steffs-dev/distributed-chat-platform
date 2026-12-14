package ru.otus.java.advanced.graduation.chatapi.conversation.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Тело запроса на открытие личного чата с собеседником.
 *
 * <p>Валидация выполняется аннотацией Bean Validation при обработке
 * запроса контроллером; нарушения дают ответ 400.
 *
 * @param targetUserId идентификатор собеседника (не должен быть пустым)
 */
public record CreatePrivateChatRequest(
        @NotBlank(message = "Не указан собеседник") String targetUserId
) {
}
