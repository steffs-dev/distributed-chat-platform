package ru.otus.java.advanced.graduation.chatcommon.security;

import java.lang.annotation.*;

/**
 * Аннотация для параметров методов-контроллеров, через которую внедряется
 * идентификатор текущего аутентифицированного пользователя.
 *
 * <p>Используется вместе с резолвером аргументов, который извлекает userId из
 * контекста безопасности (JWT-токена).</p>
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface CurrentUserId {
}
