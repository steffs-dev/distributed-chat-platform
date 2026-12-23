package ru.otus.java.advanced.graduation.chatapi.message.attachment.controller;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.service.AttachmentService;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.enums.FileType;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * REST-контроллер вложений сообщений.
 *
 * <p>Базовый путь — {@code /api/v1/attachments}. Загрузка файла регистрирует его
 * как сообщение в беседе; скачивание оригинала и превью доступно только
 * участникам той же беседы. Идентификатор вызывающего извлекается из JWT
 * ({@link CurrentUserId}).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/attachments")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AttachmentController {

    AttachmentService attachmentService;
    MessageService messageService;
    FileStorage fileStorage;
    TextTemplate textTemplate;

    /**
     * Загружает файл как сообщение в беседе.
     *
     * <p>Принимает {@code multipart/form-data}: файл сохраняется, для изображений
     * дополнительно строится превью, а само сообщение с вложением регистрируется
     * в {@link MessageService} (при ошибке после сохранения файл откатывается).
     *
     * @param userId         идентификатор вызывающего, извлекается из JWT
     * @param conversationId идентификатор беседы, в которую публикуется сообщение
     * @param caption        необязательная подпись к файлу; {@code null} трактуется как пустая
     * @param replyToId      необязательный идентификатор цитируемого сообщения;
     *                       {@code null}/пустое значение или сообщение из другой беседы — без цитаты
     * @param file           загружаемый файл
     * @return 200 OK с {@link MessageDto} созданного сообщения и его вложения
     * @throws AccessDeniedException          если вызывающему нельзя писать в эту беседу
     *                                        (не участник, либо не администратор в broadcast)
     * @throws IllegalArgumentException       если файл пуст, превышает лимит размера
     *                                        или его тип не разрешён
     * @throws IllegalStateException          если файл не удалось сохранить или сообщение не записалось
     * @throws MaxUploadSizeExceededException если multipart-запрос превышает общий лимит загрузки
     *                                        (отклоняется до контроллера, см. {@code GlobalExceptionHandler})
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageDto> upload(@CurrentUserId String userId,
                                             @RequestParam String conversationId,
                                             @RequestParam(required = false) String caption,
                                             @RequestParam(required = false) String replyToId,
                                             @RequestPart("file") MultipartFile file) {

        return ResponseEntity.ok(messageService.registerUploadedMessage(conversationId,
                userId, caption, replyToId, file));
    }

    /**
     * Скачивает оригинал вложения.
     *
     * <p>Изображения отдаются inline, остальные файлы — как вложение
     * ({@code Content-Disposition: attachment}) с именем файла из хранилища.
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param id     идентификатор вложения
     * @return 200 OK с файлом; см. {@link #serve(String, String, boolean)} про 404/500
     * @throws IllegalArgumentException если вложение с таким идентификатором не найдено
     * @throws AccessDeniedException    если вызывающий не участник беседы вложения
     */
    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@CurrentUserId String userId,
                                             @PathVariable String id) {
        return serve(userId, id, false);
    }

    /**
     * Скачивает превью (миниатюру) вложения.
     *
     * <p>Превью всегда отдаётся inline как {@code image/jpeg}; у не-изображений
     * превью нет, поэтому ответ — 404.
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param id     идентификатор вложения
     * @return 200 OK с изображением превью; см. {@link #serve(String, String, boolean)} про 404/500
     * @throws IllegalArgumentException если вложение с таким идентификатором не найдено
     * @throws AccessDeniedException    если вызывающий не участник беседы вложения
     */
    @GetMapping("/{id}/thumb")
    public ResponseEntity<Resource> thumb(@CurrentUserId String userId,
                                          @PathVariable String id) {
        return serve(userId, id, true);
    }

    /**
     * Отдаёт файл вложения или его превью участнику беседы.
     *
     * <p>Доступ проверяется по участию в беседе вложения. Ответ несёт
     * {@code X-Content-Type-Options: nosniff} и кэширующие заголовки;
     * превью кэшируется дольше оригинала (константы
     * {@link AppConstants.Attachments}).
     *
     * @param userId    идентификатор вызывающего
     * @param id        идентификатор вложения
     * @param thumbnail {@code true} — {@code thumbPath} и {@code image/jpeg} inline,
     *                  {@code false} — оригинал по {@code storagePath}
     * @return 200 OK с ресурсом файла; 404 Not Found, если путь не задан или файла
     * нет в хранилище; 500 Internal Server Error, если не удалось определить
     * размер ресурса ({@link IOException} ловится и пишется в лог)
     * @throws IllegalArgumentException если вложение с таким идентификатором не найдено
     * @throws AccessDeniedException    если вызывающий не участник беседы вложения
     */
    private ResponseEntity<Resource> serve(String userId, String id, boolean thumbnail) {
        Attachment attachment = attachmentService.findAccessibleAttachment(id, userId);

        String path = thumbnail ? attachment.getThumbPath() : attachment.getStoragePath();

        if (path == null) {
            return ResponseEntity.notFound().build();
        }

        Resource resource = fileStorage.load(path);

        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }

        String contentType = thumbnail ? "image/jpeg" : attachment.getContentType();
        boolean inline = thumbnail || FileType.IMAGE.getType().equals(attachment.getKind());
        String disposition = (inline ? "inline" : "attachment")
                + "; filename*=UTF-8''" + URLEncoder.encode(
                        attachment.getFileName(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        try {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_TYPE, contentType)
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                    .header("X-Content-Type-Options", "nosniff")
                    .header(HttpHeaders.CACHE_CONTROL,
                            thumbnail ? AppConstants.Attachments.THUMB_CACHE_AGE
                                    : AppConstants.Attachments.ATTACHMENT_CACHE_AGE)
                    .contentLength(resource.contentLength())
                    .body(resource);
        } catch (IOException e) {
            log.error(textTemplate.getClassifiedText(getClass(), "file.failed.recognize.size",
                    TextTemplate.LogType.ERROR, path, e));
            return ResponseEntity.internalServerError().build();
        }
    }
}
