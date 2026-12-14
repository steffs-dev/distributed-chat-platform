package ru.otus.java.advanced.graduation.chatapi.conversation.facade;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.UserConversationFacade;
import ru.otus.java.advanced.graduation.chatapi.conversation.service.ConversationService;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.ConversationSummary;

import java.util.List;

/**
 * Реализация публичного контракта модуля conversation
 * ({@link UserConversationFacade}).
 *
 * <p>Тонкая обёртка над {@link ConversationService}: делегирует получение
 * списка бесед пользователя, не добавляя собственной логики.
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
class UserConversationFacadeImpl implements UserConversationFacade {

    ConversationService service;

    /**
     * Возвращает список бесед пользователя, делегируя сервису бесед.
     *
     * @param userId идентификатор пользователя
     * @return краткие представления бесед пользователя (пустой, если бесед ещё нет)
     */
    @Override
    public List<ConversationSummary> getConversationsForUser(String userId) {

        return service.getUserConversations(userId);
    }
}
