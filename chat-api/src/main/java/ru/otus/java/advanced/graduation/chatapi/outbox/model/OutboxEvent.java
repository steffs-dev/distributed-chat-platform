package ru.otus.java.advanced.graduation.chatapi.outbox.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Сущность события outbox, хранящаяся в таблице {@code outbox_events}.
 *
 * <p>Представляет событие, которое должно быть опубликовано во внешнюю систему
 * (например, Kafka) асинхронно в рамках транзакции записи исходных данных.</p>
 */
@Builder
@Getter
@AllArgsConstructor
@Table("outbox_events")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxEvent {

    @Id
    String id;
    String aggregateId;
    String eventType;
    String payload;
    String status;
    LocalDateTime createdAt;
    LocalDateTime lockedUntil;

}
