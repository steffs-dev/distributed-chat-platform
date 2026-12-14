package ru.otus.java.advanced.graduation.chatapi.message.attachment.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Вложение сообщения: файл, хранящийся в файловом хранилище.
 * <p>
 * id - идентификатор вложения
 * messageId - идентификатор сообщения
 * conversationId - идентификатор беседы
 * uploaderId - идентификатор загрузчика
 * fileName - имя файла
 * contentType - MIME-тип файла
 * sizeBytes - размер файла в байтах
 * kind - тип (изображение или файл)
 * storagePath - путь к файлу в хранилище
 * thumbPath - путь к превью (для изображений)
 * createdAt - время создания
 */
@Table("attachments")
@Getter
@Builder
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Attachment {

    @Id
    String id;
    String messageId;
    String conversationId;
    String uploaderId;
    String fileName;
    String contentType;
    long sizeBytes;
    String kind;
    String storagePath;
    String thumbPath;
    LocalDateTime createdAt;
}
