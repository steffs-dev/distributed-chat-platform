package ru.otus.java.advanced.graduation.chatworker.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatworker.model.OutboxEvent;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Spring Data JDBC-репозиторий для таблицы исходящих событий {@code outbox_events}.
 *
 * <p>Предоставляет запросы для взятия событий в работу, пометки их статусов
 * и удаления старых завершённых записей.</p>
 */
public interface OutboxRepository extends CrudRepository<OutboxEvent, String> {

    /**
     * Выбирает до {@code limit} событий, готовых к обработке.
     *
     * <p>Запрос выполняется с {@code FOR UPDATE SKIP LOCKED}, что позволяет
     * нескольким экземплярам приложения безопасно разбирать очередь без
     * конфликтов блокировок.</p>
     *
     * @param now   текущее время; события IN_FLIGHT с {@code locked_until < now}
     *              считаются свободными
     * @param limit максимальное число возвращаемых событий
     * @return список событий, готовых к обработке (может быть пустым)
     */
    @Query("""
            SELECT id, aggregate_id, event_type, payload, status, created_at, locked_until
            FROM outbox_events
            WHERE status = 'PENDING'
               OR (status = 'IN_FLIGHT' AND locked_until < :now)
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """)
    List<OutboxEvent> lockPending(@Param("now") LocalDateTime now,
                                  @Param("limit") int limit);

    /**
     * Помечает указанные события как взятые в работу (IN_FLIGHT).
     *
     * @param ids   идентификаторы событий
     * @param until время истечения блокировки (lease)
     * @return число обновлённых строк
     */
    @Modifying
    @Query("""
            UPDATE outbox_events
            SET status = 'IN_FLIGHT', locked_until = :until
            WHERE id IN (:ids)
            """)
    int markInFlight(@Param("ids") List<String> ids,
                     @Param("until") LocalDateTime until);

    /**
     * Помечает событие как выполненное (DONE).
     *
     * <p>Обновление применяется только если текущий статус события — IN_FLIGHT.</p>
     *
     * @param id идентификатор события
     * @return число обновлённых строк (1 при успехе, 0 если событие не IN_FLIGHT)
     */
    @Modifying
    @Query("""
            UPDATE outbox_events SET status = 'DONE'
            WHERE id = :id AND status = 'IN_FLIGHT'
            """)
    int markDone(@Param("id") String id);

    /**
     * Удаляет завершённые события, созданные раньше указанного момента.
     *
     * @param before граничное время создания; удаляются события DONE с
     *               {@code created_at < before}
     * @return количество удалённых записей
     */
    @Modifying
    @Query("DELETE FROM outbox_events WHERE status = 'DONE' AND created_at < :before")
    int deleteDoneBefore(@Param("before") LocalDateTime before);
}
