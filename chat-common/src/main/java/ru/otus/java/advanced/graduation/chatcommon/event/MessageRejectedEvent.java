package ru.otus.java.advanced.graduation.chatcommon.event;

import lombok.Builder;

/**
 * Событие отклонения сообщения.
 * Публикуется, когда сообщение не прошло валидацию и не было сохранено.
 *
 * @param messageId      идентификатор сообщения
 * @param conversationId идентификатор беседы
 * @param userId         идентификатор пользователя-отправителя
 * @param reason         причина отклонения
 */
@Builder
public record MessageRejectedEvent(String messageId, String conversationId,
                                   String userId, String reason) {
}