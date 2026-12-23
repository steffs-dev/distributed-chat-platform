package ru.otus.java.advanced.graduation.chatapi.conversation.api;

import lombok.Builder;

/**
 * Краткое представление беседы для внешних потребителей модуля conversation.
 *
 * <p>Используется в ответах REST-контроллера и в контракте
 * {@link UserConversationFacade}: содержит только идентификатор, отображаемое
 * имя и тип беседы, без служебных полей модели.
 *
 * @param id   идентификатор беседы
 * @param name отображаемое имя беседы; для личного чата в списке пользователя —
 *             никнейм собеседника, для группового — название группы
 * @param type тип беседы (значение {@code ChatType}: {@code PRIVATE},
 *             {@code GROUP} или {@code BROADCAST})
 */
@Builder
public record ConversationSummary(String id, String name, String type) {
}
