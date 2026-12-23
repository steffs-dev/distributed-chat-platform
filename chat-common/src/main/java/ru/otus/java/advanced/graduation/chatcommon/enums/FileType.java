package ru.otus.java.advanced.graduation.chatcommon.enums;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/**
 * Тип вложения (файла) в сообщении.
 */
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public enum FileType {
    /**
     * Изображение.
     */
    IMAGE("IMAGE"),
    /**
     * Произвольный файл.
     */
    FILE("FILE");

    String type;

    FileType(String type) {
        this.type = type;
    }
}
