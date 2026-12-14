package ru.otus.java.advanced.graduation.chatcommon.event;

import lombok.Builder;

import java.util.List;

/**
 * Событие удаления сообщения.
 * Публикуется, когда сообщение удаляется и получатели должны быть уведомлены.
 *
 * @param messageId      идентификатор удалённого сообщения
 * @param conversationId идентификатор беседы
 * @param actorId        идентификатор пользователя, выполнившего удаление
 * @param recipientIds   идентификаторы получателей сообщения
 */
@Builder
public record MessageDeletedEvent(String messageId, String conversationId, String actorId,
                                  List<String> recipientIds) {
}