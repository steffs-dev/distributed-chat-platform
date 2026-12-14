package ru.otus.java.advanced.graduation.chatworker.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Свойства конфигурации chat-worker с префиксом {@code chat.worker.retention}.
 */
@Validated
@ConfigurationProperties(prefix = "chat.worker.retention")
public record WorkerProperties(
        /** Время блокировки события при взятии в работу (по умолчанию 5m). */
        @DefaultValue("5m") Duration lease,
        /** Время жизни завершённого события перед удалением (по умолчанию 7d). */
        @DefaultValue("7d") Duration outboxTtl,
        /** Размер пакета событий за один проход опроса (от 1 до 500). */
        @DefaultValue("50") @Min(1) @Max(500) int batchSize
) {
}
