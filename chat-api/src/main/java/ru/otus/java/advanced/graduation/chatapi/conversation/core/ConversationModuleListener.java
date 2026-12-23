package ru.otus.java.advanced.graduation.chatapi.conversation.core;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatapi.conversation.service.ConversationService;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageCreatedEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.UserRegistrationEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

/**
 * Слушатель событий модуля conversation.
 *
 * <p>Реагирует на события, публикуемые другими модулями, и обновляет
 * состояние бесед: время последнего сообщения при создании сообщения
 * и добавление нового пользователя в системный чат при регистрации.
 * Все обработчики помечены {@link ApplicationModuleListener}, то есть
 * вызываются в транзакции модуля-публикатора.
 */
@Slf4j
@Component
@AllArgsConstructor
public class ConversationModuleListener {

    ConversationService conversationService;
    TextTemplate textTemplate;

    /**
     * Обновляет {@code lastMessageAt} беседы по событию создания сообщения.
     *
     * @param event внутреннее событие модуля message о созданном сообщении:
     *              идентификатор и время создания используются для обновления беседы
     */
    @ApplicationModuleListener
    void onMessageCreated(MessageCreatedEvent event) {
        log.debug(textTemplate.getClassifiedText(getClass(),
                "conv.update.last_message_at", TextTemplate.LogType.DEBUG,
                event.conversationId()));
        conversationService.updateLastMessageAt(event.conversationId(), event.createdAt());
    }

    /**
     * Добавляет нового пользователя в системный чат по событию регистрации.
     *
     * @param event событие регистрации пользователя: идентификатор и время
     *              регистрации используются при добавлении участника
     */
    @ApplicationModuleListener
    void onUserRegistered(UserRegistrationEvent event) {
        log.info(textTemplate.getClassifiedText(getClass(),
                "user.add.new-to-system-chat", TextTemplate.LogType.INFO,
                event.userId()));
        conversationService.insertParticipant(event);
    }
}
