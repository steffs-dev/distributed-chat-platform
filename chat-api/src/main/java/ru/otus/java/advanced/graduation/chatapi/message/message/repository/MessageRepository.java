package ru.otus.java.advanced.graduation.chatapi.message.message.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.message.message.model.Message;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Репозиторий сообщений в беседах.
 * Расширяет {@link CrudRepository} и добавляет запросы для вставки,
 * поиска по беседе и мягкого удаления сообщений.
 */
public interface MessageRepository extends CrudRepository<Message, String> {

    /**
     * Вставляет сообщение, если записи с таким идентификатору ещё нет.
     *
     * @param id             идентификатор сообщения
     * @param conversationId идентификатор беседы
     * @param senderId       идентификатор отправителя
     * @param content        текст сообщения
     * @param type           тип сообщения
     * @param createdAt      время создания
     * @return 1, если вставка успешна; 0, если дубликат
     */
    @Modifying
    @Query("""
            INSERT INTO messages (id, conversation_id, sender_id, content, type, created_at, is_deleted)
            VALUES (:id, :conversationId, :senderId, :content, :type, :createdAt, FALSE)
            ON CONFLICT (id) DO NOTHING
            """)
    int insertIfAbsent(@Param("id") String id,
                       @Param("conversationId") String conversationId,
                       @Param("senderId") String senderId,
                       @Param("content") String content,
                       @Param("type") String type,
                       @Param("createdAt") LocalDateTime createdAt);

    /**
     * Вставляет ответное сообщение с цитированием.
     *
     * @param id             идентификатор сообщения
     * @param conversationId идентификатор беседы
     * @param senderId       идентификатор отправителя
     * @param content        текст сообщения
     * @param type           тип сообщения
     * @param createdAt      время создания
     * @param replyToId      идентификатор цитируемого сообщения
     * @return 1, если вставка успешна; 0, если дубликат
     */
    @Modifying
    @Query("""
            INSERT INTO messages (id, conversation_id, sender_id, content, type, created_at, is_deleted, reply_to_id)
            VALUES (:id, :conversationId, :senderId, :content, :type, :createdAt, FALSE, :replyToId)
            ON CONFLICT (id) DO NOTHING
            """)
    int insertReply(@Param("id") String id, @Param("conversationId") String conversationId,
                    @Param("senderId") String senderId, @Param("content") String content,
                    @Param("type") String type, @Param("createdAt") LocalDateTime createdAt,
                    @Param("replyToId") String replyToId);

    /**
     * Последние неудалённые сообщения чата, от новых к старым.
     *
     * @param conversationId идентификатор чата
     * @param limit          максимальное число строк; должен быть положительным
     * @return сообщения в порядке убывания {@code created_at}; пустой список, если истории нет
     */

    @Query("""
            SELECT id, conversation_id, sender_id, content, type, created_at, is_deleted, reply_to_id
            FROM messages
            WHERE conversation_id = :conversationId AND is_deleted = FALSE
            ORDER BY created_at DESC
            LIMIT :limit
            """)
    List<Message> findLast(@Param("conversationId") String conversationId,
                           @Param("limit") int limit);

    @Query("SELECT * FROM messages WHERE id IN (:ids)")
    List<Message> findByIds(@Param("ids") Collection<String> ids);

    @Modifying
    @Query("UPDATE messages SET is_deleted = TRUE WHERE id = :id")
    void softDelete(@Param("id") String id);

    @Query("""
            SELECT EXISTS(
                SELECT 1 FROM messages
                WHERE id = :id AND conversation_id = :cid AND is_deleted = FALSE
            )
            """)
    boolean existsInConversation(@Param("id") String id, @Param("cid") String cid);
}
