package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

import java.util.List;

/**
 * Событие публикации нового сообщения.
 * Рассылается получателям после сохранения сообщения.
 *
 * @param message      опубликованное сообщение
 * @param recipientIds идентификаторы получателей сообщения
 */
@Builder
public record MessagePublishedEvent(MessageDto message, List<String> recipientIds) {
}
