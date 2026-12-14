package ru.otus.java.advanced.graduation.chatworker.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Событие исходящей почты (outbox), хранящееся в таблице {@code outbox_events}.
 *
 * <p>Создаётся при необходимости доставить сообщение наружу (в Kafka).
 * После успешной публикации помечается как {@code DONE} и подлежит удалению
 * по истечении TTL.</p>
 */
@Builder
@Getter
@AllArgsConstructor
@Table("outbox_events")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OutboxEvent {

    @Id
    /**
     * Идентификатор события.
     */
            String id;
    /**
     * Идентификатор агрегата (используется как ключ сообщения в Kafka).
     */
    String aggregateId;
    /**
     * Тип события.
     */
    String eventType;
    /**
     * Полезная нагрузка события.
     */
    String payload;
    /**
     * Статус события (PENDING / IN_FLIGHT / DONE).
     */
    String status;
    /**
     * Время создания события.
     */
    LocalDateTime createdAt;
    /**
     * Время истечения блокировки события (lease).
     */
    LocalDateTime lockedUntil;
}
