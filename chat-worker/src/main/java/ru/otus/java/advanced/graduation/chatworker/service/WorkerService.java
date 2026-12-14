package ru.otus.java.advanced.graduation.chatworker.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatworker.model.OutboxEvent;
import ru.otus.java.advanced.graduation.chatworker.repository.OutboxRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Сервис работы с таблицей исходящих событий (outbox).
 *
 * <p>Обеспечивает атомарное взятие событий в работу, подтверждение их
 * выполнения и удаление старых завершённых записей. Все операции
 * выполняются в рамках транзакций.</p>
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class WorkerService {

    OutboxRepository outboxRepository;

    /**
     * Забирает пакет pending-событий в работу.
     *
     * <p>В рамках одной транзакции выбирает до {@code limit} событий со
     * статусом PENDING (или с истёкшим временем блокировки IN_FLIGHT) через
     * {@link OutboxRepository#lockPending(LocalDateTime, int)},
     * затем помечает их как IN_FLIGHT на время {@code duration}.</p>
     *
     * @param limit    максимальное число событий для взятия в работу
     * @param duration время блокировки события (lease), по истечении которого
     *                 событие может быть взято другим экземпляром приложения
     * @return список захваченных событий, может быть пустым, но не {@code null}
     */
    @Transactional
    public List<OutboxEvent> claim(int limit, Duration duration) {
        LocalDateTime now = LocalDateTime.now();
        List<OutboxEvent> outboxEvents = outboxRepository.lockPending(now, limit);
        if (outboxEvents.isEmpty()) {
            return Collections.emptyList();
        }

        outboxRepository.markInFlight(
                outboxEvents.stream().map(OutboxEvent::getId).toList(),
                now.plus(duration));

        return outboxEvents;
    }

    /**
     * Помечает событие как выполненное.
     *
     * @param eventId идентификатор события outbox
     */
    @Transactional
    public void markDone(String eventId) {
        outboxRepository.markDone(eventId);
    }

    /**
     * Удаляет завершённые события, созданные раньше указанного момента.
     *
     * @param ttl время жизни завершённого события; события старше
     *            {@code now - ttl} подлежат удалению
     * @return количество удалённых записей
     */
    @Transactional
    public int deleteDoneBefore(Duration ttl) {
        return outboxRepository.deleteDoneBefore(LocalDateTime.now().minus(ttl));
    }
}
