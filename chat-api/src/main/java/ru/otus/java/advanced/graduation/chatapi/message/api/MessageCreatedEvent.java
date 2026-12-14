package ru.otus.java.advanced.graduation.chatapi.message.api;

import lombok.Builder;
import ru.otus.java.advanced.graduation.chatcommon.dto.AttachmentDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.ReplyPreview;

import java.time.LocalDateTime;

/**
 * Внутреннее событие модуля 'message'.
 * Слушается модулями 'conversation' (обновление last_message_at)
 * и 'outbox' (запись в outbox_events для Kafka).
 *
 * @param messageId      идентификатор сообщения
 * @param conversationId идентификатор беседы
 * @param senderId       идентификатор отправителя
 * @param senderNickname никнейм отправителя
 * @param content        текст сообщения
 * @param createdAt      время создания
 * @param type           тип сообщения (текст, системное, вложение)
 * @param attachment     вложение, если сообщение содержит файл
 * @param replyTo        цитируемое сообщение, если есть
 */

@Builder
public record MessageCreatedEvent(String messageId,
                                  String conversationId,
                                  String senderId,
                                  String senderNickname,
                                  String content,
                                  LocalDateTime createdAt,
                                  String type,
                                  AttachmentDto attachment,
                                  ReplyPreview replyTo) {
}
