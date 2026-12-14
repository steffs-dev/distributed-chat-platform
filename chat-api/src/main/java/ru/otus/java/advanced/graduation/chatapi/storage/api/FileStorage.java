package ru.otus.java.advanced.graduation.chatapi.storage.api;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Хранилище файлов вложений.
 *
 * <p>Абстрагирует физическое хранение файлов от вызывающего кода:
 * реализация сохраняет файл и возвращает относительный путь к нему,
 * а остальные операции принимают уже сохранённый относительный путь.
 * Относительный путь не должен выходить за пределы корня хранилища —
 * попытки вида path traversal отсекаются {@link SecurityException}.
 */
public interface FileStorage {

    /**
     * Сохраняет загруженный файл в хранилище.
     *
     * @param attachmentId идентификатор вложения, используемый как базовое имя файла
     * @param extension    расширение файла без точки; пустая строка — файл
     *                     сохраняется без расширения
     * @param file         содержимое загружаемого файла
     * @return относительный путь к сохранённому файлу — в реализации
     * {@code <дата>/<attachmentId>[.<extension>]}
     * @throws IOException       если не удалось создать директории или записать файл
     * @throws SecurityException если итоговый путь выходит за пределы корня хранилища
     */
    String store(String attachmentId, String extension, MultipartFile file) throws IOException;

    /**
     * Преобразует относительный путь вложения в абсолютный путь внутри корня хранилища.
     *
     * @param relativePath относительный путь (например, возвращённый {@link #store})
     * @return нормализованный абсолютный путь к файлу внутри корня хранилища
     * @throws SecurityException если нормализованный путь выходит за пределы корня
     *                           хранилища (path traversal)
     */
    Path resolve(String relativePath);

    /**
     * Возвращает ресурс сохранённого файла для чтения или отдачи клиенту.
     *
     * @param relativePath относительный путь к файлу
     * @return ресурс, указывающий на разрешённый путь файла; если файла нет,
     * {@link Resource#exists()} вернёт {@code false}, а не исключение
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    Resource load(String relativePath);

    /**
     * Удаляет файл по относительному пути.
     *
     * <p>Идемпотентна: отсутствующий файл не является ошибкой. Ошибки
     * файловой системы при удалении не пробрасываются вызывающему коду,
     * а логируются реализацией.
     *
     * @param relativePath относительный путь к удаляемому файлу
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    void delete(String relativePath);

    /**
     * Сохраняет превью изображения вложения.
     *
     * <p>Превью всегда записывается в формате JPEG по пути
     * {@code <дата>/<attachmentId>_thumb.jpg}.
     *
     * @param attachmentId идентификатор вложения, для которого строится превью
     * @param image        изображение превью
     * @return относительный путь к сохранённому превью
     * @throws IOException       если не удалось создать директории или записать файл
     * @throws SecurityException если итоговый путь выходит за пределы корня хранилища
     */
    String storeThumbnail(String attachmentId, BufferedImage image) throws IOException;

    /**
     * Сохраняет изображение по заданному относительному пути.
     *
     * <p>В отличие от {@link #storeThumbnail(String, BufferedImage)}, путь
     * указывает вызывающий код (например, {@code avatars/<userId>-<uuid>.jpg});
     * изображение записывается в формате JPEG, а переданный путь возвращается без изменений.
     *
     * @param relativePath относительный путь назначения
     * @param image        изображение для записи
     * @return тот же относительный путь, по которому сохранено изображение
     * @throws IOException       если не удалось создать директории или записать файл
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    String storeImage(String relativePath, BufferedImage image) throws IOException;
}
