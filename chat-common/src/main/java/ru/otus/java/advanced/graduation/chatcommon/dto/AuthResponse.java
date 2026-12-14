package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

/**
 * Ответ на запрос аутентификации.
 * Содержит JWT-токен и данные пользователя.
 *
 * @param token    JWT-токен доступа
 * @param userId   идентификатор пользователя
 * @param nickname никнейм пользователя
 * @param role     роль пользователя
 */
@Builder
public record AuthResponse(String token, String userId, String nickname, String role) {
}
