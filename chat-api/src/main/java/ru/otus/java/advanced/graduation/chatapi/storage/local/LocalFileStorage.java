package ru.otus.java.advanced.graduation.chatapi.storage.local;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Реализация {@link FileStorage} в локальной файловой системе.
 *
 * <p>Файлы хранятся в корневой директории из {@link AttachmentsProperties#rootPath()},
 * шардируясь по дате загрузки: {@code <LocalDate>/<attachmentId>[.<extension>]}.
 * Временная директория загрузок ({@link AttachmentsProperties#tempPath()}) и корень
 * создаются в конструкторе. Все относительные пути нормализуются в
 * {@link #resolve(String)}: путь, выходящий за пределы корня, отклоняется
 * {@link SecurityException}. Превью и изображения из {@link #storeImage} всегда
 * записываются в JPEG независимо от исходного формата.
 */
@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class LocalFileStorage implements FileStorage {

    Path root;
    TextTemplate textTemplate;

    /**
     * Создаёт хранилище и его директории на локальной файловой системе.
     *
     * <p>Создаёт корневую директорию хранения и соседнюю временную
     * директорию для загрузок, затем пишет информационное сообщение в лог.
     *
     * @param textTemplate шаблоны сообщений для логов и текстов исключений
     * @param props        конфигурация вложений: корневая и временная директории
     * @throws IOException если не удалось создать корневую или временную директорию
     */
    public LocalFileStorage(TextTemplate textTemplate, AttachmentsProperties props) throws IOException {
        this.textTemplate = textTemplate;
        root = props.rootPath();
        Files.createDirectories(this.root);

        Files.createDirectories(props.tempPath());

        log.info(textTemplate.getClassifiedText(
                getClass(), "local.storage.creation", TextTemplate.LogType.INFO,
                root));
    }

    /**
     * Сохраняет загруженный файл в директорию текущей даты и логирует
     * размер, время записи и скорость.
     *
     * @param attachmentId идентификатор вложения, используемый как базовое имя файла
     * @param extension    расширение файла без точки; пустая строка — файл
     *                     сохраняется без расширения
     * @param file         содержимое загружаемого файла
     * @return относительный путь вида {@code <LocalDate>/<attachmentId>[.<extension>]}
     * @throws IOException       если не удалось создать директорию, записать файл
     *                           или определить его размер
     * @throws SecurityException если итоговый путь выходит за пределы корня хранилища
     */
    @Override
    public String store(String attachmentId, String extension, MultipartFile file) throws IOException {

        String relative = LocalDate.now() + "/" + attachmentId +
                (extension.isEmpty() ? "" : "." + extension);
        Path filePath = resolve(relative);
        Files.createDirectories(filePath.getParent());
        long t0 = System.nanoTime();
        file.transferTo(filePath.toFile());
        long ms = Math.max(1, (System.nanoTime() - t0) / 1_000_000);
        long size = Files.size(filePath);
        log.info(textTemplate.getClassifiedText(
                getClass(), "storage.time", TextTemplate.LogType.INFO,
                size / 1024, ms,
                String.format("%.0f", size / 1048576.0 / (ms / 1000.0)),
                filePath.getFileName()));
        return relative;
    }

    /**
     * Нормализует относительный путь и проверяет, что он остаётся внутри корня хранилища.
     *
     * @param relativePath относительный путь к файлу внутри хранилища
     * @return нормализованный абсолютный путь внутри корня хранилища
     * @throws SecurityException если нормализованный путь не начинается с корня хранилища
     */
    @Override
    public Path resolve(String relativePath) {
        Path file = root.resolve(relativePath).normalize();
        if (!file.startsWith(root)) {
            throw new SecurityException(textTemplate.format(
                    "exception.storage.path", relativePath));
        }
        return file;
    }

    /**
     * Оборачивает разрешённый путь в {@link FileSystemResource}.
     *
     * <p>Ресурс возвращается и для отсутствующего файла: его существование
     * проверяется вызывающим кодом через {@link Resource#exists()}.
     *
     * @param relativePath относительный путь к файлу
     * @return файловый ресурс разрешённого пути
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    @Override
    public Resource load(String relativePath) {
        return new FileSystemResource(resolve(relativePath));
    }

    /**
     * Удаляет файл, если он существует; отсутствующий файл ошибкой не считается.
     *
     * <p>Ошибки ввода-вывода при удалении перехватываются и логируются
     * как предупреждение, вызывающему коду не пробрасываются.
     *
     * @param relativePath относительный путь к удаляемому файлу
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    @Override
    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException e) {
            log.warn(textTemplate.getClassifiedText(
                    getClass(), "file.failed.delete", TextTemplate.LogType.WARN,
                    relativePath, e.getMessage()));
        }
    }

    /**
     * Записывает изображение превью в формате JPEG в директорию текущей даты.
     *
     * @param attachmentId идентификатор вложения, для которого строится превью
     * @param image        изображение превью
     * @return относительный путь вида {@code <LocalDate>/<attachmentId>_thumb.jpg}
     * @throws IOException       если не удалось создать директорию или записать файл
     * @throws SecurityException если итоговый путь выходит за пределы корня хранилища
     */
    @Override
    public String storeThumbnail(String attachmentId, BufferedImage image) throws IOException {
        String relative = LocalDate.now() + "/" + attachmentId + AppConstants.Attachments.THUMB_END;
        Path filePath = resolve(relative);
        Files.createDirectories(filePath.getParent());
        ImageIO.write(image, AppConstants.FileFormats.JPG, filePath.toFile());
        return relative;
    }

    /**
     * Записывает изображение в формате JPEG по заданному относительному пути,
     * создавая родительские директории при необходимости.
     *
     * @param relativePath относительный путь назначения (например, аватар пользователя)
     * @param image        изображение для записи
     * @return тот же {@code relativePath}, по которому записано изображение
     * @throws IOException       если не удалось создать директории или записать файл
     * @throws SecurityException если относительный путь выходит за пределы корня хранилища
     */
    @Override
    public String storeImage(String relativePath, BufferedImage image) throws IOException {
        Path filePath = resolve(relativePath);
        Files.createDirectories(filePath.getParent());
        ImageIO.write(image, AppConstants.FileFormats.JPG, filePath.toFile());
        return relativePath;
    }
}
