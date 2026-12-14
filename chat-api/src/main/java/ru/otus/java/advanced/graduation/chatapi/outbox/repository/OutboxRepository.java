package ru.otus.java.advanced.graduation.chatapi.outbox.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.outbox.model.OutboxEvent;

import java.time.LocalDateTime;

/**
 * Репозиторий для работы с outbox-событиями.
 */
public interface OutboxRepository extends CrudRepository<OutboxEvent, String> {

    /**
     * Вставляет новое outbox-событие со статусом {@code PENDING}.
     *
     * @param id          идентификатор события
     * @param aggregateId идентификатор агрегата (сообщения)
     * @param eventType   тип события
     * @param payload     сериализованное тело события
     * @param createdAt   время создания события
     * @return количество вставленных записей
     */
    @Modifying
    @Query("""
            INSERT INTO outbox_events (id, aggregate_id, event_type, payload, status, created_at)
            VALUES (:id, :aggregateId, :eventType, :payload, 'PENDING', :createdAt)
            """)
    int insert(@Param("id") String id,
               @Param("aggregateId") String aggregateId,
               @Param("eventType") String eventType,
               @Param("payload") String payload,
               @Param("createdAt") LocalDateTime createdAt);
}
