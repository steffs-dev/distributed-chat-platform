package ru.otus.java.advanced.graduation.chatcommon.dto;

import lombok.Builder;

/**
 * Данные вложения (файла) сообщения.
 *
 * @param id          идентификатор вложения
 * @param fileName    имя файла
 * @param contentType MIME-тип файла
 * @param size        размер файла в байтах
 * @param kind        вид вложения (изображение, файл и т.п.)
 * @param url         URL для скачивания файла
 * @param thumbUrl    URL миниатюры (для изображений, может быть null)
 */
@Builder
public record AttachmentDto(String id,
                            String fileName,
                            String contentType,
                            long size,
                            String kind,
                            String url,
                            String thumbUrl) {
}
