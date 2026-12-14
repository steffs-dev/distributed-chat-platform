/**
 * Сквозная веб-инфраструктура HTTP-слоя chat-api.
 *
 * <p>Модуль не содержит контроллеров (они вынесены в профильные модули), а только
 * общую обвязку запросов, объявленную в подпакете {@code core}:
 * <ul>
 *   <li>{@link ru.otus.java.advanced.graduation.chatapi.web.core.WebConfig} — регистрация
 *       перехватчика активности и резолвера текущего пользователя;</li>
 *   <li>{@link ru.otus.java.advanced.graduation.chatapi.web.core.UserActivityInterceptor} —
 *       извлечение пользователя из JWT и обновление времени его последней активности;</li>
 *   <li>{@link ru.otus.java.advanced.graduation.chatapi.web.core.CurrentUserIdResolver} —
 *       подстановка идентификатора пользователя в параметры контроллеров;</li>
 *   <li>{@link ru.otus.java.advanced.graduation.chatapi.web.core.GlobalExceptionHandler} —
 *       единый маппинг исключений в HTTP-ответы вида {@code {"message": "..."}}.</li>
 * </ul>
 *
 * <p>Зависимости: {@code user :: api}.
 */
@ApplicationModule(
        allowedDependencies = "user :: api"
)
package ru.otus.java.advanced.graduation.chatapi.web;

import org.springframework.modulith.ApplicationModule;