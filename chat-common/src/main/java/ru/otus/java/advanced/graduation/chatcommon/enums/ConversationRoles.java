package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Роль участника в беседе.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum ConversationRoles {
    /**
     * Обычный участник беседы.
     */
    MEMBER("MEMBER"),
    /**
     * Владелец беседы.
     */
    OWNER("OWNER");

    String description;

    ConversationRoles(String description) {
        this.description = description;
    }
}
