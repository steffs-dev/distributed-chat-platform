/**
 * Базовая конфигурация чат-платформы.
 *
 * <p>Содержит настройку безопасности (PasswordEncoder) и multipart-загрузки файлов.
 * Зависит от API сообщений и конфигурационных свойств.
 */
@ApplicationModule(allowedDependencies = {"message :: api", "config :: props"})
package ru.otus.java.advanced.graduation.chatapi.config.core;

import org.springframework.modulith.ApplicationModule;