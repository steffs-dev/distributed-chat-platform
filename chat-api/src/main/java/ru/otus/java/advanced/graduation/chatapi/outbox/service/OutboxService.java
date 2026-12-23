package ru.otus.java.advanced.graduation.chatapi.outbox.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.outbox.repository.OutboxRepository;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessagePublishedEvent;
import ru.otus.java.advanced.graduation.chatcommon.enums.EventType;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;

/**
 * Сервис работы с таблицей outbox-событий.
 *
 * <p>Инкапсулирует сохранение событий в outbox в рамках транзакции,
 * чтобы гарантировать атомарность записи исходных данных и публикации события.</p>
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxService {

    OutboxRepository outboxRepository;

    /**
     * Сохраняет событие публикации сообщения в outbox.
     *
     * @param eventId идентификатор события
     * @param event   событие публикации сообщения
     * @return количество вставленных записей
     */
    public int insert(String eventId, MessagePublishedEvent event) {

        return outboxRepository.insert(
                eventId,
                event.message().id(),
                EventType.PUBLISHED.getType(),
                JsonUtil.toJson(event),
                event.message().createdAt()
        );
    }
}
