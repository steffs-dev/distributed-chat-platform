package ru.otus.java.advanced.graduation.chatgateway.kafka;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

/**
 * Kafka-потребитель для событий создания новых бесед.
 * <p>
 * Слушает {@code NEW_CONVERSATION_TOPIC} для событий, указывающих на создание новой беседы.
 * Полезная нагрузка события доставляется пользователю, инициировавшему создание беседы
 * (идентифицируемому по ключу Kafka-сообщения), если у него есть активная WebSocket-сессия
 * на данном экземпляре шлюза.
 * </p>
 * <p>
 * Потребитель использует уникальный ID группы на экземпляр шлюза, чтобы каждый экземпляр
 * независимо обрабатывал события для своих локальных сессий.
 * </p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NewConversationConsumer {

    SessionRegistry registry;
    TextTemplate textTemplate;

    /**
     * Обрабатывает события создания новых бесед.
     * <p>
     * ID пользователя извлекается из ключа Kafka-сообщения (ключа партиции). Если у пользователя
     * есть активная сессия на данном экземпляре шлюза, полезная нагрузка события доставляется
     * в их WebSocket-соединение.
     * </p>
     *
     * @param payload JSON-полезная нагрузка события создания беседы
     * @param userId  ID пользователя, извлеченный из ключа Kafka-сообщения (ключа партиции)
     */
    @KafkaListener(topics = AppConstants.ConversationTopics.NEW_CONVERSATION_TOPIC,
            groupId = "#{@gatewayInstanceId}-new-conversation",
            properties = {"auto.offset.reset=latest"})
    public void onEvent(@Payload String payload,
                        @Header(KafkaHeaders.RECEIVED_KEY) String userId) {
        try {
            log.info(textTemplate.getClassifiedText(
                    getClass(), "message.event.chat-creation.success", TextTemplate.LogType.INFO,
                    userId));
            registry.deliver(userId, payload);
        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.event.chat-creation.failed", TextTemplate.LogType.INFO,
                    userId, e.getMessage()));
        }
    }
}