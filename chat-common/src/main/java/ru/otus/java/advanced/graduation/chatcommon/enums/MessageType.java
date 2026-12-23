package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Тип сообщения в чате.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum MessageType {
    /**
     * Системное сообщение.
     */
    SYSTEM("SYSTEM"),
    /**
     * Обычное текстовое сообщение.
     */
    TEXT("TEXT");

    String type;

    MessageType(String type) {
        this.type = type;
    }
}
