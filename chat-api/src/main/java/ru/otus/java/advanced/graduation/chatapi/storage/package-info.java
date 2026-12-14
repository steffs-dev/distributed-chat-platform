/**
 * Хранение файлов вложений и изображений-превью.
 *
 * <p>Модуль отвечает за запись, чтение и удаление файлов вложений
 * (аватаров и картинок сообщений) в локальной файловой системе,
 * а также за построение превью изображений. Публичный API модуля —
 * интерфейсы пакета {@code storage.api}; реализации находятся
 * во вложенных пакетах и недоступны другим модулям напрямую.
 */
@ApplicationModule(
        allowedDependencies = "config :: props"
)
package ru.otus.java.advanced.graduation.chatapi.storage;

import org.springframework.modulith.ApplicationModule;
