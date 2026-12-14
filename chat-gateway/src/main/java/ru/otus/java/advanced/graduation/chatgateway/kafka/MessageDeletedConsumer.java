package ru.otus.java.advanced.graduation.chatgateway.kafka;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.enums.EventType;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import java.util.Map;

/**
 * Kafka-потребитель для событий удаления сообщений.
 * <p>
 * Слушает {@code DELETED_MESSAGE_TOPIC} для событий {@link MessageDeletedEvent},
 * публикуемых при удалении сообщения. Для каждого получателя удаленного сообщения,
 * если у них есть активная WebSocket-сессия на данном экземпляре шлюза,
 * уведомление об удалении доставляется в их соединение.
 * </p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MessageDeletedConsumer {

    SessionRegistry registry;
    TextTemplate textTemplate;

    /**
     * Обрабатывает события удаления сообщений из Kafka.
     * <p>
     * Парсит {@link MessageDeletedEvent} и доставляет уведомление об удалении
     * всем получателям, у которых есть активные сессии на данном экземпляре шлюза.
     * Уведомление включает ID сообщения и ID беседы.
     * Если в событии нет получателей, логируется предупреждение и доставка не пытается выполняться.
     * </p>
     *
     * @param payload JSON-полезная нагрузка {@link MessageDeletedEvent}
     */
    @KafkaListener(topics = AppConstants.ConversationTopics.DELETED_MESSAGE_TOPIC,
            groupId = "#{@gatewayInstanceId}-deleted",
            properties = {"auto.offset.reset=latest"})
    public void onDeleted(String payload) {
        try {
            MessageDeletedEvent e = JsonUtil.MAPPER.readValue(payload, MessageDeletedEvent.class);
            String json = JsonUtil.toJson(Map.of(
                    "type", EventType.DELETED.getType(),
                    "messageId", e.messageId(),
                    "conversationId", e.conversationId()
            ));
            if (e.recipientIds() == null || e.recipientIds().isEmpty()) {
                log.warn(textTemplate.getClassifiedText(getClass(),
                        "message.delete.no-recipients", TextTemplate.LogType.WARN,
                        e.conversationId()));
                return;
            }

            for (String id : e.recipientIds()) {
                if (registry.hasLocalSession(id)) {
                    registry.deliver(id, json);
                }
            }
        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.event.delete.process.fail", TextTemplate.LogType.ERROR,
                    e.getMessage()));
        }
    }
}