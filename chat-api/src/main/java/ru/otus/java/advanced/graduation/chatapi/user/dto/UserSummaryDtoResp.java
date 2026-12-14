package ru.otus.java.advanced.graduation.chatapi.user.dto;

import lombok.Builder;

/**
 * Публичное DTO для представления пользователя в списках (поиск, участники чата).
 * <p>
 * Не содержит чувствительных данных (пароль и т.д.).
 */
@Builder
public record UserSummaryDtoResp(
        /** Уникальный идентификатор пользователя. */
        String id,

        /** Логин пользователя. */
        String login,

        /** Отображаемое имя (никнейм). */
        String nickname,

        /** URL аватарки с версионированием (null, если нет аватарки). */
        String avatarUrl
) {
}