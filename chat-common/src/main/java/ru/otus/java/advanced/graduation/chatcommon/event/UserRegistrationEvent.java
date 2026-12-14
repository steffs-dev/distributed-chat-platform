package ru.otus.java.advanced.graduation.chatcommon.event;

import java.time.LocalDateTime;

/**
 * Событие регистрации нового пользователя.
 * Публикуется в Kafka после успешной регистрации.
 *
 * @param userId    идентификатор пользователя
 * @param login     логин пользователя
 * @param createdAt время создания учётной записи
 */
public record UserRegistrationEvent(String userId, String login, LocalDateTime createdAt) {
}
