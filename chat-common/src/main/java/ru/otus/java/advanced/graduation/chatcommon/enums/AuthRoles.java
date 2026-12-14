package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Роль пользователя в системе аутентификации.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum AuthRoles {
    /**
     * Администратор системы.
     */
    ADMIN("ADMIN"),
    /**
     * Обычный пользователь.
     */
    USER("USER");

    String description;

    AuthRoles(String description) {
        this.description = description;
    }
}
