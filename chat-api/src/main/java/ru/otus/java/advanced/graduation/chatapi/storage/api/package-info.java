/**
 * Публичный API модуля хранения: {@link FileStorage} — сохранение,
 * загрузка и удаление файлов вложений, {@link ThumbnailService} —
 * построение превью изображений.
 *
 * <p>Другие модули обращаются к хранилищу только через эти интерфейсы;
 * конкретные реализации скрыты во вложенных пакетах модуля {@code storage}.
 */
@NamedInterface("api")
package ru.otus.java.advanced.graduation.chatapi.storage.api;

import org.springframework.modulith.NamedInterface;
