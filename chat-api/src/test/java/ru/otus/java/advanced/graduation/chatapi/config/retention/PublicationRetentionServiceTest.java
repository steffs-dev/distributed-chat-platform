package ru.otus.java.advanced.graduation.chatapi.config.retention;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.otus.java.advanced.graduation.chatapi.config.properties.RetentionProperties;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Проверяет вычисление границы удаления и возврат числа строк.
 * Semантика DELETE (какие строки попадают) проверяется в PublicationRetentionServiceIT
 * на реальной схеме — здесь JdbcTemplate замокан.
 */
@ExtendWith(MockitoExtension.class)
class PublicationRetentionServiceTest {

    @Mock JdbcTemplate jdbc;

    private PublicationRetentionService service(Duration ttl) {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        return new PublicationRetentionService(jdbc, new RetentionProperties(ttl), new TextTemplate(ms));
    }

    @Test
    @DisplayName("Граница = now - TTL, а не now + TTL и не сам TTL")
    void passesNowMinusTtlAsBoundary() {
        doReturn(1).when(jdbc).update(anyString(), any(Object[].class));
        long before = System.currentTimeMillis();

        service(Duration.ofDays(3)).deleteCompleted();

        ArgumentCaptor<Object> args = ArgumentCaptor.forClass(Object.class);
        verify(jdbc).update(anyString(), args.capture());

        Timestamp boundary = (Timestamp) args.getAllValues().get(0);
        long expected = Timestamp.valueOf(LocalDateTime.now().minusDays(3)).getTime();

        assertThat(boundary.getTime())
                .isCloseTo(expected, within(5_000L))
                .isLessThan(before);   // граница всегда в прошлом
    }

    @Test
    @DisplayName("TTL берётся из настроек, а не зашит в код")
    void respectsConfiguredTtl() {
        doReturn(0).when(jdbc).update(anyString(), any(Object[].class));

        service(Duration.ofHours(12)).deleteCompleted();

        ArgumentCaptor<Object> args = ArgumentCaptor.forClass(Object.class);
        verify(jdbc).update(anyString(), args.capture());

        long expected = Timestamp.valueOf(LocalDateTime.now().minusHours(12)).getTime();
        assertThat(((Timestamp) args.getAllValues().get(0)).getTime())
                .isCloseTo(expected, within(5_000L));
    }

    @Test
    void returnsRemovedCount() {
        doReturn(7).when(jdbc).update(anyString(), any(Object[].class));
        assertThat(service(Duration.ofDays(3)).deleteCompleted()).isEqualTo(7);
    }

    @Test
    @DisplayName("Нечего удалять — 0 и без исключения (ветка if removed > 0 не выполняется)")
    void zeroIsNotAnError() {
        doReturn(0).when(jdbc).update(anyString(), any(Object[].class));
        assertThatCode(() -> assertThat(service(Duration.ofDays(3)).deleteCompleted()).isZero())
                .doesNotThrowAnyException();
    }
}