package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;
import ru.otus.java.advanced.graduation.chatcommon.enums.MessageType;

import java.time.LocalDateTime;

/**
 * Данные сообщения для передачи между сервисами и клиентам.
 *
 * @param id             идентификатор сообщения
 * @param conversationId идентификатор беседы
 * @param senderId       идентификатор отправителя
 * @param senderNickname никнейм отправителя
 * @param content        содержимое сообщения
 * @param createdAt      время создания сообщения
 * @param type           тип сообщения ({@link MessageType})
 * @param attachment     вложение (может быть null)
 * @param replyTo        превью сообщения, на которое дан ответ (может быть null)
 */
@Builder
public record MessageDto(String id, String conversationId, String senderId, String senderNickname,
                         String content, LocalDateTime createdAt, String type,
                         AttachmentDto attachment, ReplyPreview replyTo) {
}
