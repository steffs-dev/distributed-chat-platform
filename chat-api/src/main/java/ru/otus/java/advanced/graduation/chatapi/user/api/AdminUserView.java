package ru.otus.java.advanced.graduation.chatapi.user.api;

import lombok.Builder;

import java.time.LocalDateTime;

/**
 * Административное представление пользователя.
 * <p>
 * Содержит полную информацию для админки: идентификаторы, учётные данные,
 * статус, временные метки и URL аватарки. Не содержит хеша пароля.
 */
@Builder
public record AdminUserView(
        /** Уникальный идентификатор пользователя. */
        String id,

        /** Логин (уникальный). */
        String login,

        /** Отображаемое имя (никнейм). */
        String nickname,

        /** Роль: USER или ADMIN. */
        String role,

        /** Флаг активности аккаунта. */
        boolean isActive,

        /** Время кика (null, если не в кике). */
        LocalDateTime kickedAt,

        /** Время последнего присутствия (heartbeat). */
        LocalDateTime lastSeenAt,

        /** URL аватарки с версионированием (null, если нет аватарки). */
        String avatarUrl
) {
}
