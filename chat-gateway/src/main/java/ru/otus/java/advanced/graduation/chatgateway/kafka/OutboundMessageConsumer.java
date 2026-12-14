package ru.otus.java.advanced.graduation.chatgateway.kafka;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessagePublishedEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import java.time.Duration;

/**
 * Kafka-потребитель для событий исходящих сообщений.
 * <p>
 * Слушает {@code OUTBOUND_MESSAGE_TOPIC} для событий {@link MessagePublishedEvent},
 * публикуемых сервисом бесед при успешном сохранении сообщения.
 * Для каждого получателя сообщения этот потребитель:
 * </p>
 * <ul>
 *   <li>Проверяет, есть ли у получателя активная локальная WebSocket-сессия на этом экземпляре шлюза</li>
 *   <li>Использует Redis для дедупликации доставки (предотвращает повторную доставку при перезапусках шлюза)</li>
 *   <li>Доставляет сообщение в WebSocket-соединение получателя через реестр сессий</li>
 * </ul>
 * <p>
 * Потребитель использует уникальный ID группы на экземпляр шлюза (включающий ID экземпляра шлюза),
 * чтобы каждый экземпляр шлюза независимо обрабатывал сообщения для своих локальных сессий.
 * </p>
 */
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboundMessageConsumer {

    SessionRegistry registry;
    ReactiveRedisTemplate<String, String> redis;

    /**
     * Обрабатывает входящие события публикации сообщений из Kafka.
     * <p>
     * Для каждого получателя в событии проверяет наличие локальной сессии и доставляет сообщение,
     * если получатель подключен к данному экземпляру шлюза. Использует дедупликацию на базе Redis
     * с TTL 1 час для предотвращения повторных доставок.
     * </p>
     *
     * @param payload JSON-полезная нагрузка {@link MessagePublishedEvent}
     * @throws Exception если десериализация JSON не удалась (передается в обработчик ошибок Kafka)
     */
    @KafkaListener(
            topics = AppConstants.ConversationTopics.OUTBOUND_MESSAGE_TOPIC,
            groupId = "#{@gatewayInstanceId}-outbound",
            properties = {"auto.offset.reset=latest"})
    public void onEvent(String payload) throws Exception {
        MessagePublishedEvent event = JsonUtil.MAPPER.readValue(payload, MessagePublishedEvent.class);
        String json = JsonUtil.toJson(event.message());

        for (String userId : event.recipientIds()) {
            if (!registry.hasLocalSession(userId)) continue;
            redis.opsForValue()
                    .setIfAbsent("delivered:" + event.message().id() + ":" + userId,
                            "1", Duration.ofHours(1))
                    .filter(created -> created)
                    .subscribe(created -> registry.deliver(userId, json));
        }
    }
}