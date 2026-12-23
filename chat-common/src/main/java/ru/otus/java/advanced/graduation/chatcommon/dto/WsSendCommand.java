package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

/**
 * Команда отправки сообщения через WebSocket.
 * Используется клиентом для отправки нового сообщения в беседу.
 *
 * @param messageId      идентификатор сообщения
 * @param conversationId идентификатор беседы
 * @param content        содержимое сообщения
 * @param replyToId      идентификатор сообщения, на которое является ответ (может быть null)
 */
@Builder
public record WsSendCommand(String messageId, String conversationId, String content, String replyToId) {
}
