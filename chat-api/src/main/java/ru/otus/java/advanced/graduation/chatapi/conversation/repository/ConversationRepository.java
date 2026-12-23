package ru.otus.java.advanced.graduation.chatapi.conversation.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.Conversation;

import java.time.LocalDateTime;

/**
 * Репозиторий бесед (таблица {@code conversations}) на Spring Data JDBC.
 *
 * <p>Помимо стандартных операций {@link CrudRepository} предоставляет
 * явную вставку беседы и обновление времени её последнего сообщения.
 */
public interface ConversationRepository extends CrudRepository<Conversation, String> {

    /**
     * Обновляет время последнего сообщения беседы.
     *
     * @param id            идентификатор беседы
     * @param lastMessageAt дата и время последнего сообщения
     */
    @Modifying
    @Query("UPDATE conversations SET last_message_at = :lastMessageAt WHERE id = :id")
    void updateLastMessageAt(@Param("id") String id, @Param("lastMessageAt") LocalDateTime lastMessageAt);


    /**
     * Вставляет новую беседу.
     *
     * @param id            идентификатор создаваемой беседы
     * @param type          тип беседы: значение {@code ChatType}
     *                      ({@code PRIVATE}, {@code GROUP} или {@code BROADCAST})
     * @param name          название беседы; может быть {@code null} (например, для личного чата)
     * @param description   описание беседы; может быть {@code null}
     * @param owner_id      идентификатор владельца (создателя) беседы
     * @param createdAt     дата и время создания беседы
     * @param isActive      активна ли беседа
     * @param lastMessageAt дата и время последнего сообщения; {@code null} для новой беседы
     */
    @Modifying
    @Query("""
            INSERT INTO conversations (id, type, name, description, owner_id, created_at, is_active, last_message_at)
            VALUES (:id, :type, :name, :description, :owner_id, :created_at, :is_active, :last_message_at)
            
            """)
    void insertConversation(@Param("id") String id,
                            @Param("type") String type,
                            @Param("name") String name,
                            @Param("description") String description,
                            @Param("owner_id") String owner_id,
                            @Param("created_at") LocalDateTime createdAt,
                            @Param("is_active") boolean isActive,
                            @Param("last_message_at") LocalDateTime lastMessageAt
    );

}
