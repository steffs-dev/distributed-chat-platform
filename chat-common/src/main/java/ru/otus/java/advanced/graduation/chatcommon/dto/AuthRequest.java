package ru.otus.java.advanced.graduation.chatcommon.dto;

/**
 * Запрос на аутентификацию пользователя.
 *
 * @param login    логин пользователя
 * @param password пароль пользователя
 */
public record AuthRequest(String login, String password) {
}
