package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Тип беседы (чата).
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum ChatType {
    /**
     * Системный чат (broadcast), где пишут только авторы.
     */
    BROADCAST("BROADCAST"),
    /**
     * Личный чат между двумя пользователями.
     */
    PRIVATE("PRIVATE"),
    /**
     * Групповой чат.
     */
    GROUP("GROUP");

    String type;

    ChatType(String type) {
        this.type = type;
    }
}
