package ru.otus.java.advanced.graduation.chatapi.outbox.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageCreatedEvent;
import ru.otus.java.advanced.graduation.chatapi.outbox.service.OutboxService;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessagePublishedEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Слушатель событий модуля outbox.
 *
 * <p>Реагирует на создание и удаление сообщений, записывая события в outbox
 * и отправляя уведомления об удалении в Kafka.</p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxModuleListener {

    OutboxService outboxService;
    ParticipantChecker participantChecker;
    KafkaTemplate<String, String> kafkaTemplate;
    TextTemplate textTemplate;

    /**
     * Записывает событие о новом сообщении в outbox в той же транзакции,
     * что и вставка самого сообщения.
     *
     * <p>Используется {@link EventListener}: для атомарности «сообщение + событие»
     * Публикацией в Kafka занимается {@code chat-worker}, читающий таблицу отдельно.</p>
     *
     * @param event внутреннее событие модуля message
     */
    @EventListener
    void onMessageCreated(MessageCreatedEvent event) {
        log.info(textTemplate.getClassifiedText(
                getClass(), "message.event.received", TextTemplate.LogType.INFO,
                event.messageId()));
        try {
            List<String> recipientIds = participantChecker
                    .getParticipantIds(event.conversationId());
            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.recipients.list", TextTemplate.LogType.INFO,
                    recipientIds));

            List<String> actualRecipients = recipientIds.stream()
                    .filter(id -> !id.equals(event.senderId()))
                    .toList();

            if (actualRecipients.isEmpty()) {
                log.debug(textTemplate.getClassifiedText(
                        getClass(), "message.recipients.only-sender", TextTemplate.LogType.DEBUG));
                return;
            }

            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.actual-recipients.list",
                    TextTemplate.LogType.INFO,
                    actualRecipients));

            MessagePublishedEvent kafkaEvent = MessagePublishedEvent.builder()
                    .message(MessageDto.builder()
                            .id(event.messageId())
                            .senderId(event.senderId())
                            .senderNickname(event.senderNickname())
                            .conversationId(event.conversationId())
                            .content(event.content())
                            .type(event.type())
                            .createdAt(event.createdAt())
                            .attachment(event.attachment())
                            .replyTo(event.replyTo())
                            .build())
                    .recipientIds(actualRecipients)
                    .build();

            String eventId = UUID.randomUUID().toString();
            int insert = outboxService.insert(eventId, kafkaEvent);
            if (insert == 0) {
                log.warn(textTemplate.getClassifiedText(
                        getClass(), "message.event.save.failed", TextTemplate.LogType.WARN
                ));
            }
            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.event.save.success", TextTemplate.LogType.INFO,
                    eventId));

        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.event.save.error", TextTemplate.LogType.ERROR,
                    e.getMessage()));
            throw e;
        }
    }

    /**
     * Обрабатывает событие удаления сообщения: отправляет его в Kafka.
     *
     * @param event событие удаления сообщения
     */
    @ApplicationModuleListener
    public void onDeleteMessage(MessageDeletedEvent event) {
        try {
            String json = JsonUtil.toJson(event);

            kafkaTemplate.send(AppConstants.ConversationTopics.DELETED_MESSAGE_TOPIC, event.messageId(), json);
            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.event.delete.send.success", TextTemplate.LogType.INFO,
                    event.messageId(), event.recipientIds().size()));
        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.event.delete.send.fail", TextTemplate.LogType.ERROR,
                    event.messageId(), e.getMessage()));
        }
    }
}
