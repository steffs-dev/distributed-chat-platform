package ru.otus.java.advanced.graduation.chatapi.conversation.model;

import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Участник беседы — запись таблицы {@code conversation_participants}.
 *
 * <p>Связывает пользователя с беседой; пара
 * ({@code conversationId}, {@code userId}) уникальна в таблице.
 * Роль хранится строковым значением {@code ConversationRoles}
 * ({@code OWNER} или {@code MEMBER}).
 */
@Builder
@Getter
@AllArgsConstructor
@Table("conversation_participants")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ConversationParticipant {

    /**
     * Идентификатор записи участника (суррогатный).
     */
    @Id
    Long id;

    /**
     * Идентификатор беседы, участником которой является пользователь.
     */
    String conversationId;

    /**
     * Идентификатор пользователя-участника.
     */
    String userId;

    /**
     * Роль участника в беседе: значение {@code ConversationRoles} ({@code OWNER} или {@code MEMBER}).
     */
    String role;

    /**
     * Дата и время вступления в беседу.
     */
    LocalDateTime joinedAt;

    /**
     * Дата и время, до которого участник прочитал сообщения беседы.
     */
    LocalDateTime lastReadAt;
}
