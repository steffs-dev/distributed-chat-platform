package ru.otus.java.advanced.graduation.chatapi.conversation.dto;

import lombok.Builder;

/**
 * Пара «чат — никнейм собеседника» для личных чатов.
 *
 * <p>Результат запроса никнеймов остальных участников чатов используется
 * сервисом, чтобы подставить никнейм собеседника вместо служебного имени
 * личного чата в представлении {@code ConversationSummary}.
 *
 * @param conversationId идентификатор беседы
 * @param nickname       никнейм другого участника этой беседы
 */
@Builder
public record ConversationNicknameDto(String conversationId, String nickname) {
}
