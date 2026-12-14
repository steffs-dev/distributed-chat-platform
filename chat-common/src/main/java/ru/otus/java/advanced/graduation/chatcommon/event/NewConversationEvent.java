package ru.otus.java.advanced.graduation.chatcommon.event;

import lombok.Builder;

/**
 * Событие создания новой беседы.
 * Публикуется в Kafka после успешного создания диалога или группового чата.
 *
 * @param conversationId   идентификатор беседы
 * @param conversationName название беседы
 * @param conversationType тип беседы ({@link ru.otus.java.advanced.graduation.chatcommon.enums.ChatType})
 * @param creatorId        идентификатор создателя беседы
 */
@Builder
public record NewConversationEvent(
        String conversationId,
        String conversationName,
        String conversationType,
        String creatorId
) {
}
