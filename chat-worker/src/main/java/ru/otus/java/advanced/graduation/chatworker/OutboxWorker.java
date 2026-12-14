package ru.otus.java.advanced.graduation.chatworker;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatworker.config.WorkerProperties;
import ru.otus.java.advanced.graduation.chatworker.model.OutboxEvent;
import ru.otus.java.advanced.graduation.chatworker.service.WorkerService;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Рабочий процесс исходящего сообщения (outbox).
 *
 * <p>Регулярно опрашивает таблицу исходящих событий через {@link WorkerService},
 * публикует события в топик {@code OUTBOUND_MESSAGE_TOPIC} Kafka и подтверждает
 * их доставку. Также выполняет периодическое удаление завершённых событий
 * (retention) по истечении TTL.</p>
 *
 * @see WorkerService
 * @see WorkerProperties
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxWorker {

    WorkerService workerService;
    KafkaTemplate<String, String> kafka;
    TextTemplate textTemplate;
    WorkerProperties props;

    /**
     * Один проход опроса outbox-таблицы.
     *
     * <p>Забирает пакет из {@code props.batchSize()} pending-событий через
     * {@link WorkerService#claim(int, Duration)} и отправляет каждое
     * в Kafka. При успешной публикации событие помечается завершённым через
     * {@link WorkerService#markDone(String)}. Ошибки публикации логируются на
     * уровне WARN, но не пробрасываются выше, чтобы обработка остальных
     * событий не прерывалась.</p>
     */
    @Scheduled(fixedDelay = 1000)
    public void poll() {
        List<OutboxEvent> outboxEvents = workerService.claim(props.batchSize(),
                props.lease());
        if (outboxEvents.isEmpty()) {
            return;
        }
        log.info(textTemplate.getClassifiedText(
                getClass(), "worker.event.found", TextTemplate.LogType.INFO,
                outboxEvents.size()));

        for (OutboxEvent event : outboxEvents) {
            try {
                kafka.send(AppConstants.ConversationTopics.OUTBOUND_MESSAGE_TOPIC, event.getAggregateId(), event.getPayload())
                        .get(3, TimeUnit.SECONDS);
                workerService.markDone(event.getId());
                log.debug(textTemplate.getClassifiedText(
                        getClass(), "worker.event.published", TextTemplate.LogType.DEBUG,
                        event.getId(), event.getAggregateId()));
            } catch (Exception e) {
                log.warn(textTemplate.getClassifiedText(
                        getClass(), "worker.event.not-published", TextTemplate.LogType.WARN,
                        event.getId(), e.getMessage()));
            }
        }
    }

    /**
     * Удаляет завершённые события, созданные раньше истечения TTL.
     *
     * <p>Вызывает {@link WorkerService#deleteDoneBefore(Duration)}
     * со значением {@code props.outboxTtl()}. Если удалено хотя бы одна
     * запись, фиксирует информационное сообщение в логе.</p>
     */
    @Scheduled(cron = "${chat.worker.retention-cron:0 05 2 * * *}")
    public void deleteDoneBefore() {
        int removed = workerService.deleteDoneBefore(props.outboxTtl());
        if (removed > 0) {
            log.info(textTemplate.getClassifiedText(getClass(),
                    "worker.retention.done",
                    TextTemplate.LogType.INFO, removed));
        }
    }
}
