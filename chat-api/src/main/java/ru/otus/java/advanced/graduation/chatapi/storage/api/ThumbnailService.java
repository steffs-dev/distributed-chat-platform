package ru.otus.java.advanced.graduation.chatapi.storage.api;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Генерация изображений-превью из файлов изображений.
 *
 * <p>Реализация читает исходный файл с диска и возвращает уменьшенное
 * изображение в памяти; сохранение превью в хранилище — обязанность
 * вызывающего кода (см. {@link FileStorage#storeThumbnail}).
 * Если исходное изображение не удаётся прочитать или декодировать,
 * методы возвращают {@code null}, а не исключение: вызывающий код
 * должен проверять результат.
 */
public interface ThumbnailService {

    /**
     * Строит превью исходного изображения с сохранением пропорций.
     *
     * <p>Размер превью ограничен настроенными шириной и высотой
     * ({@code chat.attachments.thumbWidth/thumbHeight}); изображение
     * меньшего размера не увеличивается.
     *
     * @param source путь к файлу исходного изображения
     * @return превью или {@code null}, если изображение не удалось
     * прочитать или декодировать
     * @throws IllegalArgumentException если настроенный размер превью
     *                                  не положителен
     */
    BufferedImage render(Path source);

    /**
     * Строит квадратное превью исходного изображения.
     *
     * <p>Исходное изображение обрезается по центру до квадрата
     * и масштабируется к стороне {@code size}.
     *
     * @param source путь к файлу исходного изображения
     * @param size   сторона квадратного превью в пикселях
     * @return квадратное превью {@code size}×{@code size} или {@code null},
     * если изображение не удалось прочитать или декодировать
     * @throws IllegalArgumentException если {@code size} не положителен
     */
    BufferedImage renderSquare(Path source, int size);
}
