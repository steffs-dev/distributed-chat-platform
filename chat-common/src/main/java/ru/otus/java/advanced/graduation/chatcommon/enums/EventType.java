package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Тип события сообщения, публикуемого в Kafka / Redis Pub/Sub.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum EventType {
    /**
     * Сообщение опубликовано.
     */
    PUBLISHED("MESSAGE_PUBLISHED"),
    /**
     * Сообщение удалено.
     */
    DELETED("MESSAGE_DELETED"),
    /**
     * Сообщение отклонено.
     */
    REJECTED("MESSAGE_REJECTED");

    String type;

    EventType(String type) {
        this.type = type;
    }
}
