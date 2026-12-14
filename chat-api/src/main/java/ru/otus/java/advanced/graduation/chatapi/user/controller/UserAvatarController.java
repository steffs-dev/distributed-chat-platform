package ru.otus.java.advanced.graduation.chatapi.user.controller;


import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * REST-контроллер аватарки пользователя: загрузка своей и отдача любой.
 *
 * <p>Базовый путь — {@code /api/v1/users}. Отдача поддерживает условный запрос:
 * аватарка версионируется временем обновления ({@link #avatarVersion(User)}),
 * при совпадении {@code If-None-Match} возвращается 304 без тела.
 */
@RestController
@RequestMapping("/api/v1/users")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserAvatarController {

    UserService userService;
    FileStorage fileStorage;

    /**
     * Загружает аватарку текущего пользователя.
     *
     * <p>Принимает {@code multipart/form-data}; изображение обрезается в квадрат
     * и сохраняется как JPEG. Прежняя аватарка заменяется (старый файл удаляется).
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param file   загружаемое изображение
     * @return 200 OK с одноэлементной картой {@code {"avatarUrl": ...}} — URL новой аватарки
     * @throws IllegalArgumentException если пользователь не найден, файл пуст или слишком
     *                                  большой, тип не является изображением, либо файл не читается как изображение
     * @throws IllegalStateException    если не удалось сохранить файл
     */
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadAvatar(
            @CurrentUserId String userId,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(Map.of("avatarUrl", userService.setAvatar(userId, file)));
    }

    /**
     * Отдаёт аватарку пользователя.
     *
     * <p>Всегда отвечает JPEG с {@code Cache-Control: private, max-age=60} и ETag
     * по версии аватарки; при совпадении {@code If-None-Match} — 304 без тела.
     *
     * @param userId      идентификатор вызывающего, извлекается из JWT
     * @param id          идентификатор владельца аватарки
     * @param ifNoneMatch заголовок {@code If-None-Match} из запроса, может отсутствовать
     * @return 200 OK с изображением; 304 Not Modified, если ETag совпал;
     * 404 Not Found, если пользователь не найден, аватарка не задана
     * или файл отсутствует в хранилище
     */
    @GetMapping("/{id}/avatar")
    public ResponseEntity<Resource> avatar(@CurrentUserId String userId,
                                           @PathVariable String id,
                                           @RequestHeader(value =
                                                   HttpHeaders.IF_NONE_MATCH, required =
                                                   false) String ifNoneMatch) {
        User user = userService.findById(id).orElse(null);

        if (user == null || user.getAvatarPath() == null) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = fileStorage.load(user.getAvatarPath());
        if (!resource.exists()) return ResponseEntity.notFound().build();

        String etag = "\"" + avatarVersion(user) + "\"";
        CacheControl cache = CacheControl.maxAge(Duration.ofSeconds(60)).cachePrivate();
        if (etagMatches(ifNoneMatch, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .eTag(etag)
                    .cacheControl(cache)
                    .build();
        }

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(cache)
                .eTag(etag)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }

    /**
     * Версия аватарки для ETag: время её обновления в миллисекундах UTC.
     *
     * @param owner владелец аватарки
     * @return {@code avatarUpdatedAt} в epoch milli, либо {@code 0}, если время не задано
     */
    private static long avatarVersion(User owner) {
        LocalDateTime updated = owner.getAvatarUpdatedAt();
        return updated == null ? 0L : updated.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    /**
     * Проверяет совпадение заголовка {@code If-None-Match} с текущим ETag.
     *
     * <p>Заголовок может содержать список кандидатов через запятую; слабый
     * префикс {@code W/} игнорируется, значение {@code *} совпадает всегда.
     *
     * @param header значение заголовка {@code If-None-Match}, может быть {@code null}
     * @param etag   текущий ETag в кавычках
     * @return {@code true}, если один из кандидатов равен {@code etag} или {@code *};
     * {@code false} для отсутствующего/пустого заголовка и при отсутствии совпадений
     */
    private static boolean etagMatches(String header, String etag) {
        if (header == null || header.isBlank()) return false;
        for (String candidate : header.split(",")) {
            String value = candidate.trim();
            if (value.startsWith("W/")) value = value.substring(2);
            if ("*".equals(value) || etag.equals(value)) return true;
        }
        return false;
    }
}
