/**
 * Административное API чат-платформы.
 *
 * <p>Модуль предоставляет endpoints для управления пользователями:
 * деактивация, кик, активация. Все операции доступны только пользователям
 * с ролью администратора.
 */
@ApplicationModule(
        allowedDependencies = {"user :: api"}
)
package ru.otus.java.advanced.graduation.chatapi.admin;

import org.springframework.modulith.ApplicationModule;