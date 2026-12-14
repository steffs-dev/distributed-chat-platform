/**
 * Публичный API модуля пользователей (NamedInterface "api").
 * <p>
 * Этот пакет содержит только интерфейсы, DTO и record'ы, предназначенные
 * для использования другими модулями (message, chat и др.). Внутренние
 * реализации скрыты благодаря {@code CLOSED} модулю.
 *
 * <h3>Основные типы</h3>
 * <ul>
 *   <li>{@link UserService} — полный сервисный контракт (аутентификация, профиль, админка)</li>
 *   <li>{@link UserInfoFacade} — минимальный контракт для чтения инфо о пользователе</li>
 *   <li>{@link UserManagementFacade} — административные операции</li>
 *   <li>{@link AdminUserView} — админское представление пользователя</li>
 *   <li>{@link UserSummaryDtoResp} — краткое представление для списков</li>
 * </ul>
 *
 * @since 1.0
 */
@NamedInterface("api")
package ru.otus.java.advanced.graduation.chatapi.user.api;

import org.springframework.modulith.NamedInterface;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;