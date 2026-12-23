package ru.otus.java.advanced.graduation.chatapi.config.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DeserializationException;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

/**
 * Конфигурация обработки ошибок Kafka consumer'ов.
 *
 * <p>Настраивает {@link DefaultErrorHandler} с экспоненциальным бэкофом
 * и публикацией в DLQ. Неперехватываемые исключения (десериализация,
 * некорректные аргументы) не ретраятся.</p>
 *
 * <p>Поведение обработчика:
 * <ul>
 *   <li>Максимум 3 попытки с экспоненциальным бэкофом (1с, 2с, 4с)</li>
 *   <li>Публикация в DLQ с сохранением партиции (если в допустимом диапазоне)</li>
 *   <li>Коммит офсета после успешной обработки или отправки в DLQ</li>
 *   <li>Логирование каждой попытки ретрая</li>
 * </ul>
 *
 * @see DefaultErrorHandler
 * @see DeadLetterPublishingRecoverer
 * @see ExponentialBackOffWithMaxRetries
 */
@Slf4j
@Configuration
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class KafkaErrorHandlingConfig {

    KafkaTemplate<String, String> kafkaTemplate;
    TextTemplate textTemplate;

    /**
     * Создаёт и настраивает глобальный обработчик ошибок для Kafka listener'ов.
     *
     * <p>Конфигурация:
     * <ul>
     *   <li>Максимум 3 попытки с экспоненциальным бэкофом (1с, 2с, 4с)</li>
     *   <li>Публикация в DLQ с сохранением партиции (если в допустимом диапазоне)</li>
     *   <li>Коммит офсета после успешной обработки или отправки в DLQ</li>
     *   <li>Логирование каждой попытки ретрая</li>
     * </ul>
     *
     * <p>Исключения, которые НЕ ретраятся (непосредственно отправляются в DLQ):
     * <ul>
     *   <li>{@link DeserializationException} — ошибки десериализации сообщений</li>
     *   <li>{@link JsonProcessingException} — ошибки парсинга JSON</li>
     *   <li>{@link IllegalArgumentException} — некорректные аргументы</li>
     * </ul>
     *
     * @return настроенный {@link DefaultErrorHandler}
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(1_000);
        backOff.setMultiplier(2.0);

        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> {
                    int partition = record.partition();
                    if (partition >= AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS) {
                        log.warn(textTemplate.getClassifiedText(getClass(),
                                "kafka.partition.range.fail",
                                TextTemplate.LogType.WARN,
                                partition));
                        partition = -1;
                    }
                    return new org.apache.kafka.common.TopicPartition(
                            AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC_DLT, partition);
                });
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);

        handler.setCommitRecovered(true);
        handler.addNotRetryableExceptions(
                DeserializationException.class,
                JsonProcessingException.class,
                IllegalArgumentException.class);

        handler.setRetryListeners((record, ex, attempt) ->
                log.warn(textTemplate.getClassifiedText(getClass(), "kafka.retry.attempt",
                        TextTemplate.LogType.WARN,
                        record.topic(), record.partition(), record.offset(),
                        attempt, ex.getMessage())));
        return handler;
    }
}
