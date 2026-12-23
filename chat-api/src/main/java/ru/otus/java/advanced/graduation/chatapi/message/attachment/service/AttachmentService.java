package ru.otus.java.advanced.graduation.chatapi.message.attachment.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.repository.AttachmentRepository;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.enums.FileType;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Сервис вложений сообщений: загрузка файлов, создание превью,
 * проверка доступа участников беседы и сохранение вложений.
 */
@Slf4j
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AttachmentService {

    FileStorage storage;
    ParticipantChecker checker;
    AttachmentRepository attachmentRepository;
    ThumbnailService thumbnailService;
    TextTemplate textTemplate;
    AttachmentsProperties props;

    /**
     * Загружает файл как вложение беседы: валидация доступа, размера и типа,
     * сохранение файла и, для изображений, создание превью.
     *
     * @param conversationId идентификатор беседы
     * @param senderId       идентификатор отправителя
     * @param file           загружаемый файл
     * @return созданная сущность {@link Attachment} (ещё не сохранённая в БД)
     * @throws AccessDeniedException    если отправитель не может писать в беседу
     * @throws IllegalArgumentException если файл пуст, превышает лимит размера
     *                                  или его тип не разрешён
     * @throws IllegalStateException    если не удалось сохранить файл в хранилище
     */
    public Attachment upload(String conversationId, String senderId, MultipartFile file) {
        if (!checker.canWrite(conversationId, senderId)) {
            throw new AccessDeniedException(textTemplate.format("exception.chat.access"));
        }

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(textTemplate.format("exception.file.empty"));
        }

        if (file.getSize() > props.maxSize().toBytes()) {
            throw new IllegalArgumentException(
                    textTemplate.format("exception.file.too-big",
                            props.maxSize().toMegabytes()));
        }

        String contentType = normalizeType(file.getContentType());

        if (!props.isAllowed(contentType)) {
            throw new IllegalArgumentException(
                    textTemplate.format("exception.file.type",
                            contentType));
        }

        String attachmentId = UUID.randomUUID().toString();
        String messageId = UUID.randomUUID().toString();
        String fileName = normalizeName(file.getOriginalFilename());
        String extension = extensionOf(fileName);
        String kind = props.isImage(contentType) ?
                FileType.IMAGE.getType() : FileType.FILE.getType();

        String path;
        String thumbPath = null;
        try {
            path = storage.store(attachmentId, extension, file);
            if (FileType.IMAGE.getType().equals(kind)) {
                BufferedImage thumb = thumbnailService.render(storage.resolve(path));
                if (thumb != null) {
                    try {
                        thumbPath = storage.storeThumbnail(attachmentId, thumb);
                    } catch (Exception e) {
                        log.warn(textTemplate.getClassifiedText(getClass(),
                                "file.failed.save.preview", TextTemplate.LogType.WARN,
                                e.getMessage()));
                    }
                }
            }
        } catch (IOException e) {
            log.error(textTemplate.getClassifiedText(getClass(),
                    "file.failed.save", TextTemplate.LogType.ERROR, e.getMessage()));
            throw new IllegalStateException(textTemplate.format("exception.file.save"));
        }
        return Attachment.builder()
                .id(attachmentId)
                .messageId(messageId)
                .conversationId(conversationId)
                .uploaderId(senderId)
                .fileName(fileName)
                .contentType(contentType)
                .sizeBytes(file.getSize())
                .kind(kind)
                .storagePath(path)
                .thumbPath(thumbPath)
                .createdAt(LocalDateTime.now())
                .build();
    }

    /**
     * Удаляет файл и превью вложения из хранилища.
     *
     * @param attachment вложение для удаления
     */
    public void delete(Attachment attachment) {
        storage.delete(attachment.getStoragePath());
        if (attachment.getThumbPath() != null) {
            storage.delete(attachment.getThumbPath());
        }
    }

    private String normalizeType(String declared) {
        return declared == null ? "application/octet-stream"
                : declared.toLowerCase(Locale.ROOT).split(";")[0].trim();
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) return "file";
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        return cleaned.length() > 200 ? cleaned.substring(cleaned.length() - 200)
                : cleaned;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ext.matches("[a-z0-9]{1,8}") ? ext : "";
    }

    /**
     * Возвращает вложение, если оно доступно участнику беседы.
     *
     * @param attachmentId идентификатор вложения
     * @param userId       идентификатор пользователя
     * @return {@link Attachment}
     * @throws IllegalArgumentException если вложение не найдено
     * @throws AccessDeniedException    если пользователь не участник беседы
     */
    @Transactional(readOnly = true)
    public Attachment findAccessibleAttachment(String attachmentId, String userId) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new IllegalArgumentException(textTemplate.format(
                        "exception.file.not-found"
                )));

        if (!checker.isParticipant(attachment.getConversationId(), userId)) {
            throw new AccessDeniedException(textTemplate.format("exception.file.access"));
        }
        return attachment;
    }

    /**
     * Возвращает вложение по идентификатору сообщения.
     *
     * @param messageId идентификатор сообщения
     * @return {@link Optional} с {@link Attachment}
     */
    public Optional<Attachment> findByMessageId(String messageId) {
        return attachmentRepository.findByMessageId(messageId);
    }


    /**
     * Возвращает вложения по идентификаторам сообщений.
     *
     * @param ids идентификаторы сообщений
     * @return список {@link Attachment}
     */
    public List<Attachment> findByMessageIds(List<String> ids) {
        return attachmentRepository.findByMessageIds(ids);
    }

    /**
     * Сохраняет информацию о вложении в БД.
     *
     * @param attachment вложение
     */
    public void insertAttachment(Attachment attachment) {
        attachmentRepository.insertAttachment(attachment);
    }
}
