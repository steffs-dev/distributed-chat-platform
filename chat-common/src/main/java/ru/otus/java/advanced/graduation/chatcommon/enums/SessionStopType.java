package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Тип завершения сессии пользователя.
 * Определяет, может ли пользователь повторно войти после завершения сессии.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum SessionStopType {
    /**
     * Кик сессии — пользователь может перезайти.
     */
    KICK("KICK"),
    /**
     * Бан — пользователь не может войти.
     */
    BAN("BAN");

    String type;

    SessionStopType(String type) {
        this.type = type;
    }
}
