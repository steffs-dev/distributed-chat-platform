package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

/**
 * Краткое preview содержимого сообщения, на которое дан ответ.
 *
 * @param id             идентификатор исходного сообщения
 * @param senderId       идентификатор автора исходного сообщения
 * @param senderNickname имя автора исходного сообщения
 * @param content        содержимое исходного сообщения
 * @param kind           тип содержимого (текст, вложение и т.п.)
 * @param attachmentId   идентификатор вложения (может быть null)
 * @param thumbUrl       URL миниатюры вложения (может быть null)
 */
@Builder
public record ReplyPreview(String id, String senderId, String senderNickname,
                           String content, String kind, String attachmentId, String thumbUrl) {
}
