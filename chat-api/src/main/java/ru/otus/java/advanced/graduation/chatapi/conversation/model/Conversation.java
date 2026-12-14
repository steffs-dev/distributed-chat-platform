package ru.otus.java.advanced.graduation.chatapi.conversation.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Чат — запись таблицы {@code conversations}.
 *
 * <p>Тип беседы хранится строковым значением {@code ChatType}
 * ({@code PRIVATE}, {@code GROUP}, {@code BROADCAST}); для личных чатов
 * {@code name} и {@code description} не заполняются.
 */
@Builder
@Getter
@AllArgsConstructor
@Table("conversations")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Conversation {

    /**
     * Идентификатор беседы.
     */
    @Id
    String id;

    /**
     * Тип беседы: значение {@code ChatType} ({@code PRIVATE}, {@code GROUP}, {@code BROADCAST}).
     */
    String type;

    /**
     * Название беседы; для группового чата — имя группы, для личного чата может быть {@code null}.
     */
    String name;

    /**
     * Описание беседы; может быть {@code null}.
     */
    String description;

    /**
     * Идентификатор владельца (создателя) беседы.
     */
    String ownerId;

    /**
     * Дата и время создания беседы.
     */
    LocalDateTime createdAt;

    /**
     * Активна ли беседа; неактивные беседы не участвуют в отправке сообщений и не попадают в списки.
     */
    boolean isActive;

    /**
     * Дата и время последнего сообщения в беседе; {@code null}, если сообщений ещё не было.
     */
    LocalDateTime lastMessageAt;

}
