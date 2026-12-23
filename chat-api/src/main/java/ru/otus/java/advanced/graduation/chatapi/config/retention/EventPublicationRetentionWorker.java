package ru.otus.java.advanced.graduation.chatapi.config.retention;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Планировщик периодической очистки таблицы публикаций событий.
 *
 * <p>Запускается по cron-расписанию (по умолчанию в 02:15 каждый день).
 * Делегирует работу {@link PublicationRetentionService}.</p>
 */
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class EventPublicationRetentionWorker {

    PublicationRetentionService service;

    /**
     * Выполняет очистку завершённых публикаций.
     *
     * <p>Cron-выражение настраивается свойством {@code chat.retention.cron}.</p>
     */
    @Scheduled(cron = "${chat.retention.cron:0 15 2 * * *}")
    public void purge() {
        service.deleteCompleted();
    }
}
