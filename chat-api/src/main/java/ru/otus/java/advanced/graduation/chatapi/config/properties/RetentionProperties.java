package ru.otus.java.advanced.graduation.chatapi.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Свойства политики хранения данных.
 *
 * @param publicationsTtl время жизни завершённых публикаций событий
 *                        (по умолчанию 3 дня)
 */
@Validated
@ConfigurationProperties(prefix = "chat.retention")
public record RetentionProperties(
        @DefaultValue("3d") Duration publicationsTtl
) {
}
