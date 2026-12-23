/**
 * Модуль управления пользователями.
 * <p>
 * Содержит сущности, репозитории, сервисы, фасады и REST-контроллеры
 * для регистрации, аутентификации, управления профилем, аватарками
 * и административных операций над пользователями.
 *
 * <h3>Архитектура</h3>
 * <ul>
 *   <li>{@code model} — JPA-сущность {@link User}</li>
 *   <li>{@code repository} — Spring Data JDBC репозиторий</li>
 *   <li>{@code service} — бизнес-логика ({@link UserServiceImpl})</li>
 *   <li>{@code facade} — публичные API для других модулей:
 *       <ul>
 *         <li>{@link UserInfoFacade} — базовая инфа (никнейм, поиск)</li>
 *         <li>{@link UserManagementFacade} — админские операции</li>
 *       </ul>
 *   </li>
 *   <li>{@code api} — интерфейсы и DTO/record'ы публичного контракта</li>
 *   <li>{@code controller} — REST endpoints (/api/v1/users)</li>
 *   <li>{@code dto} — DTO для внешнего представления</li>
 * </ul>
 *
 * <h3>Модульность</h3>
 * Модуль помечен {@link org.springframework.modulith.ApplicationModule.Type#CLOSED},
 * поэтому его внутренние классы недоступны снаружи. Взаимодействие с другими модулями
 * происходит только через {@code api} пакет (NamedInterface).
 *
 * @since 1.0
 */
@ApplicationModule(type = ApplicationModule.Type.CLOSED)
package ru.otus.java.advanced.graduation.chatapi.user;

import org.springframework.modulith.ApplicationModule;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.service.UserServiceImpl;