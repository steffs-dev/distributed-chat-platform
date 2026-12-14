package ru.otus.java.advanced.graduation.chatgateway.kafka;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.enums.EventType;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageRejectedEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import java.util.Map;

/**
 * Kafka-потребитель для событий отклонения сообщений.
 * <p>
 * Слушает {@code REJECTED_MESSAGE_TOPIC} для событий {@link MessageRejectedEvent},
 * публикуемых, когда сервис бесед отклоняет сообщение (например, из-за ошибок валидации,
 * проблем с правами доступа или отсутствия беседы). Если у отправителя есть активная
 * WebSocket-сессия на данном экземпляре шлюза, уведомление об отклонении доставляется
 * в их соединение.
 * </p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MessageRejectedConsumer {

    SessionRegistry registry;
    TextTemplate textTemplate;

    /**
     * Обрабатывает события отклонения сообщений из Kafka.
     * <p>
     * Парсит {@link MessageRejectedEvent} и доставляет уведомление об отклонении
     * в WebSocket-соединение отправителя, если он подключен к данному экземпляру шлюза.
     * Уведомление включает ID сообщения и причину отклонения.
     * </p>
     *
     * @param payload JSON-полезная нагрузка {@link MessageRejectedEvent}
     */
    @KafkaListener(topics = AppConstants.ConversationTopics.REJECTED_MESSAGE_TOPIC,
            groupId = "#{@gatewayInstanceId}-rejected",
            properties = {"auto.offset.reset=latest"})
    public void onRejected(String payload) {
        try {
            MessageRejectedEvent e = JsonUtil.MAPPER.readValue(payload, MessageRejectedEvent.class);
            if (!registry.hasLocalSession(e.userId())) return;
            registry.deliver(e.userId(), JsonUtil.toJson(Map.of(
                    "type", EventType.REJECTED.getType(),
                    "messageId", e.messageId(),
                    "reason", e.reason())));
            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.event.send.declined", TextTemplate.LogType.INFO,
                    e.messageId()));
        } catch (Exception ex) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.event.send.failed", TextTemplate.LogType.ERROR,
                    ex.getMessage()));
        }
    }
}