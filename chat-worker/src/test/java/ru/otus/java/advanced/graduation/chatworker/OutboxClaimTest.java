package ru.otus.java.advanced.graduation.chatworker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.otus.java.advanced.graduation.chatworker.model.OutboxEvent;
import ru.otus.java.advanced.graduation.chatworker.service.WorkerService;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatCode;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "spring.flyway.enabled=false")
@MockBean(OutboxWorker.class)
@Sql(scripts = "/sql/outbox.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class OutboxClaimTest {

    @Container
    static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", PG::getJdbcUrl);
        r.add("spring.datasource.username", PG::getUsername);
        r.add("spring.datasource.password", PG::getPassword);
    }

    @Autowired
    WorkerService worker;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate template;

    private void row(String id, String status, LocalDateTime created, LocalDateTime lockedUntil) {
        jdbc.update("""
                INSERT INTO outbox_events (id, aggregate_id, event_type, payload, status, created_at, locked_until)
                VALUES (?,?,?,?,?,?,?)
                """, id, "agg-" + id, "MESSAGE_PUBLISHED", "{}", status,
                Timestamp.valueOf(created), lockedUntil == null ? null : Timestamp.valueOf(lockedUntil));
    }

    @BeforeEach
    void cleanOutbox() {
        jdbc.execute("TRUNCATE TABLE outbox_events");
    }

    @Test
    @DisplayName("Забираем PENDING и просроченный IN_FLIGHT; свежий IN_FLIGHT и DONE не трогаем")
    void claimSelection() {
        LocalDateTime now = LocalDateTime.now();
        row("pending", "PENDING", now.minusMinutes(5), null);
        row("expired", "IN_FLIGHT", now.minusMinutes(4), now.minusMinutes(1));
        row("fresh", "IN_FLIGHT", now.minusMinutes(3), now.plusMinutes(10));
        row("done", "DONE", now.minusMinutes(2), null);

        List<OutboxEvent> claimed = worker.claim(50, Duration.ofMinutes(2));

        assertThat(claimed).extracting(OutboxEvent::getId)
                .containsExactlyInAnyOrder("pending", "expired");
        
        assertThat(status("pending")).isEqualTo("IN_FLIGHT");
        assertThat(status("expired")).isEqualTo("IN_FLIGHT");
        assertThat(status("fresh")).isEqualTo("IN_FLIGHT");
        assertThat(status("done")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("markDone переводит в DONE только из IN_FLIGHT")
    void markDoneIsConditional() {
        row("p", "PENDING", LocalDateTime.now(), null);
        worker.markDone("p");
        assertThat(status("p")).isEqualTo("PENDING");

        worker.claim(10, Duration.ofMinutes(2));
        worker.markDone("p");
        assertThat(status("p")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("Retention удаляет только DONE старше границы")
    void retention() {
        LocalDateTime now = LocalDateTime.now();
        row("old-done", "DONE", now.minusDays(10), null);
        row("new-done", "DONE", now.minusDays(1), null);
        row("old-pending", "PENDING", now.minusDays(10), null);

        int removed = worker.deleteDoneBefore(Duration.ofDays(7));

        assertThat(removed).isEqualTo(1);
        assertThat(status("old-pending")).isEqualTo("PENDING");
        assertThat(status("new-done")).isEqualTo("DONE");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("SKIP LOCKED: два параллельных воркера не получают одни и те же события")
    void concurrentClaimDisjoint() throws Exception {
        for (int i = 0; i < 20; i++) row("c-" + i, "PENDING", LocalDateTime.now(), null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<List<String>> job = () -> template.execute(s ->
                worker.claim(10, Duration.ofMinutes(5)).stream().map(OutboxEvent::getId).toList());

        Future<List<String>> a = pool.submit(job);
        Future<List<String>> b = pool.submit(job);
        List<String> first = a.get(10, TimeUnit.SECONDS);
        List<String> second = b.get(10, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(first).hasSize(10);
        assertThat(second).hasSize(10);
        assertThat(first).doesNotContainAnyElementsOf(second);
    }

    private String status(String id) {
        return jdbc.queryForObject("SELECT status FROM outbox_events WHERE id = ?", String.class, id);
    }

    @Test
    @DisplayName("Пустая таблица — claim возвращает пустой список")
    void claimEmptyReturnsEmpty() {
        List<OutboxEvent> claimed = worker.claim(50, Duration.ofMinutes(2));
        assertThat(claimed).isEmpty();
    }

    @Test
    @DisplayName("claim(0, lease) возвращает пустой список и не меняет статус")
    void claimZeroReturnsEmpty() {
        row("r", "PENDING", LocalDateTime.now(), null);

        List<OutboxEvent> claimed = worker.claim(0, Duration.ofMinutes(2));

        assertThat(claimed).isEmpty();
        assertThat(status("r")).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("claim уважает batchSize / LIMIT")
    void claimRespectsBatchSize() {
        for (int i = 0; i < 5; i++) row("r-" + i, "PENDING", LocalDateTime.now(), null);

        List<OutboxEvent> claimed = worker.claim(2, Duration.ofMinutes(2));

        assertThat(claimed).hasSize(2);
        // два самых старых (порядок вставки) ушли в IN_FLIGHT, остальные — PENDING
        assertThat(status("r-0")).isEqualTo("IN_FLIGHT");
        assertThat(status("r-1")).isEqualTo("IN_FLIGHT");
        assertThat(status("r-2")).isEqualTo("PENDING");
        assertThat(status("r-3")).isEqualTo("PENDING");
        assertThat(status("r-4")).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("claim соблюдает ORDER BY created_at (сначала старые)")
    void claimOrdersByCreatedAt() {
        LocalDateTime now = LocalDateTime.now();
        row("newest", "PENDING", now, null);
        row("oldest", "PENDING", now.minusMinutes(10), null);
        row("middle", "PENDING", now.minusMinutes(5), null);

        List<OutboxEvent> claimed = worker.claim(2, Duration.ofMinutes(2));

        assertThat(claimed).extracting(OutboxEvent::getId)
                .containsExactly("oldest", "middle");
    }

    @Test
    @DisplayName("claim проставляет locked_until ≈ now + lease")
    void claimSetsLockedUntilToNowPlusLease() {
        row("r", "PENDING", LocalDateTime.now(), null);
        Duration lease = Duration.ofMinutes(2);
        LocalDateTime before = LocalDateTime.now();

        worker.claim(10, lease);

        LocalDateTime lockedUntil = jdbc.queryForObject(
                "SELECT locked_until FROM outbox_events WHERE id = ?",
                LocalDateTime.class, "r");
        LocalDateTime after = LocalDateTime.now();

        assertThat(lockedUntil)
                .isAfterOrEqualTo(before.plus(lease).minusSeconds(1))
                .isBeforeOrEqualTo(after.plus(lease).plusSeconds(1));
    }

    @Test
    @DisplayName("claim возвращает события с прочитанными из БД полями; статус в БД меняется на IN_FLIGHT")
    void claimReturnsFullyPopulatedEvent() {
        LocalDateTime created = LocalDateTime.now().minusMinutes(5);
        jdbc.update("""
            INSERT INTO outbox_events (id, aggregate_id, event_type, payload, status, created_at, locked_until)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """, "e-1", "agg-1", "MESSAGE_PUBLISHED", "{\"key\":\"val\"}",
                "PENDING", Timestamp.valueOf(created), null);

        List<OutboxEvent> claimed = worker.claim(10, Duration.ofMinutes(2));

        OutboxEvent event = claimed.get(0);
        // Поля, прочитанные в момент SELECT — включая status = PENDING
        assertThat(event.getId()).isEqualTo("e-1");
        assertThat(event.getAggregateId()).isEqualTo("agg-1");
        assertThat(event.getEventType()).isEqualTo("MESSAGE_PUBLISHED");
        assertThat(event.getPayload()).isEqualTo("{\"key\":\"val\"}");
        assertThat(event.getStatus()).isEqualTo("PENDING");
        assertThat(event.getCreatedAt()).isNotNull();

        assertThat(status("e-1")).isEqualTo("IN_FLIGHT");
    }

    @Test
    @DisplayName("markDone на несуществующий id не падает")
    void markDoneUnknownIdNoop() {
        assertThatCode(() -> worker.markDone("ghost"))
                .doesNotThrowAnyException();
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM outbox_events", Integer.class);
        assertThat(count).isZero();
    }

    @Test
    @DisplayName("markDone идемпотентен: повторный вызов не меняет статус")
    void markDoneIdempotent() {
        row("r", "PENDING", LocalDateTime.now(), null);
        worker.claim(10, Duration.ofMinutes(2));
        worker.markDone("r");

        assertThat(status("r")).isEqualTo("DONE");
        worker.markDone("r");                       // повторный
        assertThat(status("r")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("markDone работает и после истечения lease (статус всё ещё IN_FLIGHT)")
    void markDoneAfterLeaseExpired() {
        LocalDateTime now = LocalDateTime.now();
        row("r", "IN_FLIGHT", now.minusMinutes(10), now.minusMinutes(1));

        worker.markDone("r");

        assertThat(status("r")).isEqualTo("DONE");
    }

    @Test
    @DisplayName("Повторный claim сразу после первого — пустой (все в IN_FLIGHT с активным lease)")
    void reClaimIsEmpty() {
        row("r", "PENDING", LocalDateTime.now(), null);
        worker.claim(10, Duration.ofMinutes(5));

        List<OutboxEvent> second = worker.claim(10, Duration.ofMinutes(5));

        assertThat(second).isEmpty();
    }

    @Test
    @DisplayName("Просроченный IN_FLIGHT снова claimable")
    void expiredLeaseReclaimable() {
        LocalDateTime now = LocalDateTime.now();
        row("expired", "IN_FLIGHT", now.minusMinutes(10), now.minusMinutes(1));

        List<OutboxEvent> claimed = worker.claim(10, Duration.ofMinutes(2));

        assertThat(claimed).extracting(OutboxEvent::getId).containsExactly("expired");
        assertThat(status("expired")).isEqualTo("IN_FLIGHT");
    }

    @Test
    @DisplayName("deleteDoneBefore с 0 кандидатов возвращает 0 и ничего не удаляет")
    void deleteDoneBeforeNoop() {
        row("new-done", "DONE", LocalDateTime.now().minusHours(1), null);

        int removed = worker.deleteDoneBefore(Duration.ofDays(7));

        assertThat(removed).isZero();
        assertThat(status("new-done")).isEqualTo("DONE");
    }
}