package ru.otus.java.advanced.graduation.chatapi.message.attachment.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторий вложений сообщений.
 * Расширяет {@link CrudRepository} и добавляет запросы для сохранения
 * и поиска вложений по идентификатору сообщения.
 */
public interface AttachmentRepository extends CrudRepository<Attachment, String> {

    /**
     * Сохраняет вложение в БД.
     *
     * @param attachment вложение
     */
    @Modifying
    @Query("""
            INSERT INTO attachments (id, message_id, conversation_id, uploader_id,
                                     file_name, content_type, size_bytes, kind, storage_path, 
                                     thumb_path, created_at)
            VALUES (:#{#attachment.id}, 
                    :#{#attachment.messageId}, 
                    :#{#attachment.conversationId}, 
                    :#{#attachment.uploaderId},
                    :#{#attachment.fileName}, 
                    :#{#attachment.contentType}, 
                    :#{#attachment.sizeBytes}, 
                    :#{#attachment.kind}, 
                    :#{#attachment.storagePath}, 
                    :#{#attachment.thumbPath}, 
                    :#{#attachment.createdAt}
                    )
            """)
    void insertAttachment(@Param("attachment") Attachment attachment);

    /**
     * Возвращает вложение по идентификатору сообщения.
     *
     * @param messageId идентификатор сообщения
     * @return {@link Optional} с {@link Attachment}
     */
    @Query("SELECT * FROM attachments WHERE message_id = :messageId")
    Optional<Attachment> findByMessageId(@Param("messageId") String messageId);

    /**
     * Возвращает вложения по идентификаторам сообщений.
     *
     * @param messageIds идентификаторы сообщений
     * @return список {@link Attachment}
     */
    @Query("SELECT * FROM attachments WHERE message_id IN (:messageIds)")
    List<Attachment> findByMessageIds(@Param("messageIds") Collection<String> messageIds);
}
