package ru.otus.java.advanced.graduation.chatapi.config.retention;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

/**
 * Семантика чистки на реальной схеме Flyway.
 *
 * <p>Тест транзакционный: и вставки, и DELETE откатываются, соседние тесты не страдают.</p>
 */
@SpringBootTest
@Transactional
class PublicationRetentionServiceIT extends AbstractContainerTest {

    /** Имя из V3__modulith_events.sql. */
    private static final String TABLE = "event_publication";

    @Autowired PublicationRetentionService service;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM " + TABLE);
    }

    private void row(String id, LocalDateTime publication, LocalDateTime completion) {
        jdbc.update("""
                INSERT INTO %s (id, listener_id, event_type, serialized_event,
                                publication_date, completion_date)
                VALUES (?,?,?,?,?,?)
                """.formatted(TABLE),
                id, "test-listener", "java.lang.String", "{}",
                Timestamp.valueOf(publication),
                completion == null ? null : Timestamp.valueOf(completion));
    }

    private boolean exists(String id) {
        Integer n = jdbc.queryForObject(
                "SELECT count(*) FROM " + TABLE + " WHERE id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    @Test
    @DisplayName("Удаляются только завершённые старше TTL (по умолчанию 3 суток)")
    void deletesOnlyOldCompleted() {
        LocalDateTime now = LocalDateTime.now();
        row("old-done", now.minusDays(10), now.minusDays(9));
        row("fresh-done", now.minusDays(1), now.minusHours(2));
        row("old-pending", now.minusDays(30), null);

        int removed = service.deleteCompleted();

        assertThat(removed).isEqualTo(1);
        assertThat(exists("old-done")).isFalse();
        assertThat(exists("fresh-done")).isTrue();
        assertThat(exists("old-pending")).isTrue();
    }

    @Test
    @DisplayName("Незавершённые не удаляются никогда — по ним работает переотправка при старте")
    void neverTouchesIncomplete() {
        LocalDateTime ancient = LocalDateTime.now().minusYears(1);
        row("incomplete", ancient, null);

        assertThat(service.deleteCompleted()).isZero();
        assertThat(exists("incomplete")).isTrue();
    }

    @Test
    @DisplayName("Граница считается по completion_date, а не по publication_date")
    void boundaryUsesCompletionDate() {
        LocalDateTime now = LocalDateTime.now();
        // опубликовано давно, завершено только что — удалять нельзя
        row("old-pub-new-completion", now.minusDays(30), now.minusMinutes(1));

        assertThat(service.deleteCompleted()).isZero();
        assertThat(exists("old-pub-new-completion")).isTrue();
    }

    @Test
    @DisplayName("Повторный вызов идемпотентен")
    void secondCallRemovesNothing() {
        LocalDateTime now = LocalDateTime.now();
        row("x", now.minusDays(10), now.minusDays(10));

        assertThat(service.deleteCompleted()).isEqualTo(1);
        assertThat(service.deleteCompleted()).isZero();
    }
}