package ru.otus.java.advanced.graduation.chatapi.conversation.api;

import java.util.List;

/**
 * Публичный контракт модуля conversation для внешних потребителей.
 *
 * <p>Единственная точка входа для других модулей: получение списка бесед
 * пользователя в кратком представлении ({@link ConversationSummary}).
 * Реализация — {@code UserConversationFacadeImpl} в пакете {@code facade}.
 */
public interface UserConversationFacade {

    /**
     * Возвращает список бесед пользователя.
     *
     * <p>Для личных чатов отображаемое имя — никнейм собеседника; беседы
     * упорядочены по времени последнего сообщения.
     *
     * @param userId идентификатор пользователя
     * @return краткие представления бесед пользователя (пустой, если бесед ещё нет)
     */
    List<ConversationSummary> getConversationsForUser(String userId);
}
