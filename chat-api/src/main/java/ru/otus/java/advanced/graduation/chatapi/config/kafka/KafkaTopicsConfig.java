package ru.otus.java.advanced.graduation.chatapi.config.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;

/**
 * Конфигурация Kafka-топиков чат-платформы.
 *
 * <p>Все топики создаются с одинаковым числом партиций и реплик,
 * определёнными в {@link AppConstants.Defaults}. Конфигурация автоматически
 * регистрирует все топики как Spring-бины при старте приложения.</p>
 *
 * <p>Список настраиваемых топиков:
 * <ul>
 *   <li>{@link AppConstants.ConversationTopics#NEW_CONVERSATION_TOPIC} — создание чатов</li>
 *   <li>{@link AppConstants.ConversationTopics#NEW_MESSAGE_TOPIC} — входящие сообщения</li>
 *   <li>{@link AppConstants.ConversationTopics#NEW_MESSAGE_TOPIC_DLT} — DLT для входящих сообщений</li>
 *   <li>{@link AppConstants.ConversationTopics#DELETED_MESSAGE_TOPIC} — удаление сообщений</li>
 *   <li>{@link AppConstants.ConversationTopics#REJECTED_MESSAGE_TOPIC} — отклонённые сообщения</li>
 *   <li>{@link AppConstants.ConversationTopics#OUTBOUND_MESSAGE_TOPIC} — исходящие сообщения</li>
 * </ul>
 *
 * @see AppConstants.ConversationTopics
 * @see AppConstants.Defaults
 */
@Configuration
public class KafkaTopicsConfig {

    /**
     * Создаёт топик для событий создания новых чатов.
     *
     * @return настроенный топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#NEW_CONVERSATION_TOPIC}
     */
    @Bean
    public NewTopic newConversationTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.NEW_CONVERSATION_TOPIC)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .build();
    }

    /**
     * Создаёт топик для входящих сообщений.
     *
     * @return настроенный топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#NEW_MESSAGE_TOPIC}
     */
    @Bean
    public NewTopic incomingMessagesTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .build();
    }

    /**
     * Создаёт Dead Letter Topic для входящих сообщений.
     *
     * <p>Используется политикой {@code cleanup.policy=delete} для автоматической
     * очистки старых записей. Топик получает сообщения, которые не удалось
     * обработать после исчерпания попыток ретрая.</p>
     *
     * @return настроенный DLT-топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#NEW_MESSAGE_TOPIC_DLT}
     */
    @Bean
    public NewTopic incomingMessagesDltTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC_DLT)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .config("cleanup.policy", "delete")
                .build();
    }

    /**
     * Создаёт топик для событий удаления сообщений.
     *
     * @return настроенный топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#DELETED_MESSAGE_TOPIC}
     */
    @Bean
    public NewTopic deleteMessageTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.DELETED_MESSAGE_TOPIC)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .build();
    }

    /**
     * Создаёт топик для отклонённых сообщений.
     *
     * <p>Сюда публикуются события {@link ru.otus.java.advanced.graduation.chatcommon.event.MessageRejectedEvent}
     * когда сообщение не может быть обработано из-за ошибки доступа.</p>
     *
     * @return настроенный топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#REJECTED_MESSAGE_TOPIC}
     */
    @Bean
    public NewTopic rejectMessageTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.REJECTED_MESSAGE_TOPIC)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .build();
    }

    /**
     * Создаёт топик для исходящих сообщений (рассылка участникам чата).
     *
     * @return настроенный топик {@link NewTopic} с именем из
     *         {@link AppConstants.ConversationTopics#OUTBOUND_MESSAGE_TOPIC}
     */
    @Bean
    public NewTopic outboundMessageTopic() {
        return TopicBuilder.name(AppConstants.ConversationTopics.OUTBOUND_MESSAGE_TOPIC)
                .partitions(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS)
                .replicas(AppConstants.Defaults.DEFAULT_REPLICAS)
                .build();
    }
}