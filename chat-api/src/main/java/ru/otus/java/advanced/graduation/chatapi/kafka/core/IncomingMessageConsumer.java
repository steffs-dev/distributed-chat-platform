package ru.otus.java.advanced.graduation.chatapi.kafka.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageRejectedEvent;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

/**
 * Kafka consumer для обработки входящих сообщений чата.
 *
 * <p>Прослушивает топик {@link AppConstants.ConversationTopics#NEW_MESSAGE_TOPIC}
 * и делегирует обработку сообщений в {@link MessageService}. В случае ошибки
 * доступа ({@link AccessDeniedException}) публикует событие отклонения
 * в топик {@link AppConstants.ConversationTopics#REJECTED_MESSAGE_TOPIC}.</p>
 *
 * <p>Использует группу потребителей {@link AppConstants.Defaults#KAFKA_CHAT_API_GROUP_ID}.</p>
 *
 * @see MessageService
 * @see AppConstants.ConversationTopics
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class IncomingMessageConsumer {

    KafkaTemplate<String, String> kafkaTemplate;
    MessageService messageService;
    TextTemplate textTemplate;

    /**
     * Обрабатывает входящее сообщение из Kafka.
     *
     * <p>Десериализует JSON в {@link IncomingMessageDto} и передаёт
     * его в {@link MessageService#handle(IncomingMessageDto)}. При успешной
     * обработке логирует информацию. Если возникает {@link AccessDeniedException},
     * логирует ошибку и отправляет {@link MessageRejectedEvent} в топик
     * отклонённых сообщений.</p>
     *
     * @param payload JSON-строка с данными входящего сообщения
     * @throws Exception при ошибках десериализации JSON, ошибках отправки в Kafka
     *                   или других непредвиденных ошибках обработки
     */
    @KafkaListener(topics = AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC,
            groupId = AppConstants.Defaults.KAFKA_CHAT_API_GROUP_ID)
    public void onMessage(String payload) throws Exception {
        log.info(textTemplate.getClassifiedText(getClass(), "kafka.received",
                TextTemplate.LogType.INFO, payload));
        IncomingMessageDto dto = JsonUtil.fromJson(payload, IncomingMessageDto.class);
        try {
            messageService.handle(dto);
            log.info(textTemplate.getClassifiedText(getClass(), "kafka.process.successfully",
                    TextTemplate.LogType.INFO, dto.messageId()));
        } catch (AccessDeniedException e) {
            log.error(textTemplate.getClassifiedText(getClass(), "kafka.process.declined",
                    TextTemplate.LogType.ERROR, dto.messageId(), e.getMessage()));
            try {
                String json = JsonUtil.toJson(MessageRejectedEvent.builder()
                        .messageId(dto.messageId())
                        .conversationId(dto.conversationId())
                        .userId(dto.senderId())
                        .reason(e.getMessage())
                        .build());
                kafkaTemplate.send(AppConstants.ConversationTopics.REJECTED_MESSAGE_TOPIC, dto.senderId(), json);
            } catch (Exception ex) {
                log.error(textTemplate.getClassifiedText(getClass(), "kafka.process.failed",
                        TextTemplate.LogType.ERROR, ex.getMessage()));
            }
        }
    }
}
