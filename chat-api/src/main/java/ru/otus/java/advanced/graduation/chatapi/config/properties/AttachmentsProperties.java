package ru.otus.java.advanced.graduation.chatapi.config.properties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

/**
 * Свойства конфигурации вложений и аватаров.
 *
 * <p>Все пути нормализуются в {@link #rootPath()} и {@link #tempPath()}.
 * Методы {@link #isImage(String)} и {@link #isAllowed(String)} выполняют
 * нечувствительную к регистру проверку MIME-типа.</p>
 *
 * @param root            корневая директория хранения (по умолчанию ./data/attachments)
 * @param maxSize         максимальный размер одного файла (по умолчанию 20MB)
 * @param maxRequestSize  максимальный размер всего multipart-запроса (по умолчанию 25MB)
 * @param allowedTypes    разрешённые MIME-типы для вложений
 * @param imageTypes      MIME-типы, считающиеся изображениями (для превью)
 * @param thumbWidth      ширина превью в пикселях (по умолчанию 264, диапазон 32-2048)
 * @param thumbHeight     высота превью в пикселях (по умолчанию 180, диапазон 32-2048)
 * @param avatarSize      размер стороны квадратного аватара (по умолчанию 256, диапазон 32-1024)
 * @param avatarMaxSize   максимальный размер файла аватара (по умолчанию 5MB)
 */
@Validated
@ConfigurationProperties(prefix = "chat.attachments")
public record AttachmentsProperties(
        @DefaultValue("./data/attachments") @NotBlank String root,
        @DefaultValue("20MB") DataSize maxSize,
        @DefaultValue("25MB") DataSize maxRequestSize,

        @DefaultValue({"image/png", "image/jpeg", "image/gif", "image/webp",
                "application/pdf", "text/plain", "text/csv", "application/zip",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"})
        @NotEmpty Set<String> allowedTypes,

        @DefaultValue({"image/png", "image/jpeg", "image/gif", "image/webp"})
        @NotEmpty Set<String> imageTypes,

        @DefaultValue("264") @Min(32) @Max(2048) int thumbWidth,
        @DefaultValue("180") @Min(32) @Max(2048) int thumbHeight,
        @DefaultValue("256") @Min(32) @Max(1024) int avatarSize,
        @DefaultValue("5MB") DataSize avatarMaxSize
) {

    /**
     * Возвращает нормализованный абсолютный путь к корневой директории.
     *
     * @return абсолютный путь к корню хранения вложений
     */
    public Path rootPath() {
        return Path.of(root).toAbsolutePath().normalize();
    }

    /**
     * Возвращает путь к временной директории для загрузок.
     *
     * <p>Директория создаётся как сосед корневой: {@code uploads-tmp}.</p>
     *
     * @return путь к временной директории
     */
    public Path tempPath() {
        return rootPath().resolveSibling("uploads-tmp");
    }

    /**
     * Проверяет, является ли MIME-тип изображением.
     *
     * @param contentType MIME-тип для проверки
     * @return {@code true}, если тип входит в список {@link #imageTypes}
     */
    public boolean isImage(String contentType) {
        return contentType != null && imageTypes.contains(contentType.toLowerCase(Locale.ROOT));
    }

    /**
     * Проверяет, разрешён ли MIME-тип для загрузки.
     *
     * @param contentType MIME-тип для проверки
     * @return {@code true}, если тип входит в список {@link #allowedTypes}
     */
    public boolean isAllowed(String contentType) {
        return contentType != null && allowedTypes.contains(contentType.toLowerCase(Locale.ROOT));
    }
}
