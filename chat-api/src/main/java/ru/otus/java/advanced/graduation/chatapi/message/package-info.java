/**
 * Модуль чата — работа с сообщениями, вложениями и событиями их создания.
 *
 * <p>Зависимости: {@code user :: api}, {@code storage :: api}, {@code config :: props}.
 */
@ApplicationModule(
        allowedDependencies = {"user :: api", "storage :: api", "config :: props"}

)
package ru.otus.java.advanced.graduation.chatapi.message;

import org.springframework.modulith.ApplicationModule;