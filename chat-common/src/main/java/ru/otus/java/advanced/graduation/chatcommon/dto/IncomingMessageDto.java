package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

/**
 * Входящее сообщение от клиента через WebSocket.
 *
 * @param messageId   идентификатор сообщения (генерируется клиентом)
 * @param conversationId идентификатор беседы
 * @param senderId    идентификатор отправителя
 * @param content     содержимое сообщения
 * @param replyTo     идентификатор сообщения, на которое является ответ (может быть null)
 */
@Builder
public record IncomingMessageDto(String messageId, String conversationId,
                                 String senderId, String content, String replyTo) {

    /**
     * Создаёт входящее сообщение без ссылки на ответ.
     *
     * @param messageId   идентификатор сообщения
     * @param conversationId идентификатор беседы
     * @param senderId    идентификатор отправителя
     * @param content     содержимое сообщения
     */
    public IncomingMessageDto(String messageId, String conversationId, String senderId, String content) {
        this(messageId, conversationId, senderId, content, null);
    }
}
