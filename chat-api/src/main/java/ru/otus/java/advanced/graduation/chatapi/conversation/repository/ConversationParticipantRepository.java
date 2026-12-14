package ru.otus.java.advanced.graduation.chatapi.conversation.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.Conversation;
import ru.otus.java.advanced.graduation.chatapi.conversation.dto.ConversationNicknameDto;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.ConversationParticipant;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторий участников бесед (таблица {@code conversation_participants})
 * на Spring Data JDBC.
 *
 * <p>Помимо стандартных операций {@link CrudRepository} предоставляет
 * запросы, используемые при формировании списка бесед пользователя:
 * поиск личного чата между двумя пользователями, список бесед участника
 * и никнеймы собеседников по личным чатам.
 */
public interface ConversationParticipantRepository extends CrudRepository<ConversationParticipant, Long> {

    /**
     * Добавляет участника в беседу, если такой записи ещё нет.
     *
     * <p> При конфликте по паре ({@code conversation_id}, {@code user_id})
     *  существующая запись не изменяется.
     *
     * @param conversationId идентификатор беседы
     * @param userId         идентификатор добавляемого пользователя
     * @param role           роль участника: значение {@code ConversationRoles}
     *                       ({@code OWNER} или {@code MEMBER})
     * @param joinedAt       дата и время вступления в беседу
     * @param lastReadAt     дата и время, до которого участник прочитал сообщения
     */
    @Modifying
    @Query("""
            INSERT INTO conversation_participants (conversation_id, user_id, role, joined_at, last_read_at)
            VALUES (:conversationId, :userId, :role, :joinedAt, :lastReadAt)
            ON CONFLICT (conversation_id, user_id) DO NOTHING
            """)
    void insertParticipant(@Param("conversationId") String conversationId,
                           @Param("userId") String userId,
                           @Param("role") String role,
                           @Param("joinedAt") LocalDateTime joinedAt,
                           @Param("lastReadAt") LocalDateTime lastReadAt);

    /**
     * Возвращает всех участников беседы.
     *
     * @param conversationId идентификатор беседы
     * @return записи участников беседы (пустой список, если участников нет
     * или беседа не существует)
     */
    @Query("SELECT * FROM conversation_participants WHERE conversation_id = :conversationId")
    List<ConversationParticipant> findByConversationId(@Param("conversationId") String conversationId);

    /**
     * Возвращает запись участника по паре «беседа — пользователь».
     *
     * @param conversationId идентификатор беседы
     * @param userId         идентификатор пользователя
     * @return запись участника, либо {@link Optional#empty()}, если пользователь
     * не является участником беседы
     */
    @Query("SELECT * FROM conversation_participants WHERE conversation_id = :conversationId AND user_id = :userId")
    Optional<ConversationParticipant> findByConversationIdAndUserId(
            @Param("conversationId") String conversationId,
            @Param("userId") String userId);

    /**
     * Ищет личный чат между двумя пользователями.
     *
     * @param user1 идентификатор первого пользователя
     * @param user2 идентификатор второго пользователя
     * @return идентификатор существующего личного ({@code PRIVATE}) чата
     * между пользователями, либо {@link Optional#empty()}, если такого чата нет
     */
    @Query("""
            SELECT c.id FROM conversations c
            JOIN conversation_participants p1 ON c.id = p1.conversation_id AND p1.user_id = :user1
            JOIN conversation_participants p2 ON c.id = p2.conversation_id AND p2.user_id = :user2
            WHERE c.type = 'PRIVATE'
            """)
    Optional<String> findPrivateChatId(@Param("user1") String user1, @Param("user2") String user2);

    /**
     * Возвращает активные беседы пользователя, от недавно активных к давним.
     *
     * @param userId идентификатор пользователя
     * @return беседы, в которых пользователь участвует, упорядоченные по
     * {@code last_message_at} по убыванию (беседы без сообщений — в конце),
     * затем по дате создания по убыванию; пустой список, если бесед нет
     */
    @Query("""
            SELECT c.id, c.type, c.name, c.description, c.owner_id, c.created_at, c.is_active, c.last_message_at
            FROM conversations c
            JOIN conversation_participants cp ON c.id = cp.conversation_id
            WHERE cp.user_id = :userId AND c.is_active = TRUE
            ORDER BY c.last_message_at DESC NULLS LAST, c.created_at DESC
            """)
    List<Conversation> findConversationsByUserId(@Param("userId") String userId);

    /**
     * Возвращает никнеймы остальных участников по списку бесед.
     *
     * <p>Используется для отображения личных чатов: по каждому переданному
     * идентификатору беседы возвращается никнейм участника, отличного
     * от вызывающего.
     *
     * @param chatIds список идентификаторов бесед
     * @param userId  идентификатор пользователя, которого нужно исключить из результатов
     * @return пары «идентификатор беседы — никнейм другого участника»
     */
    @Query("""
            SELECT cp.conversation_id, u.nickname
            FROM conversation_participants cp
            JOIN users u ON cp.user_id = u.id
            WHERE cp.conversation_id IN (:chatIds)
              AND cp.user_id != :userId
            """)
    List<ConversationNicknameDto> findOtherParticipantNicknames(
            @Param("chatIds") List<String> chatIds,
            @Param("userId") String userId
    );

}
