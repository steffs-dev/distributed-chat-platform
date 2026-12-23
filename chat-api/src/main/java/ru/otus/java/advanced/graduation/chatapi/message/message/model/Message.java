package ru.otus.java.advanced.graduation.chatapi.message.message.model;


import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Сообщение в беседе.
 * <p>
 * id - идентификатор сообщения
 * conversationId - идентификатор беседы
 * senderId - идентификатор отправителя
 * content - текст сообщения
 * type - тип сообщения (текст, системное, вложение)
 * createdAt - время создания
 * isDeleted - признак мягкого удаления
 * replyToId - идентификатор цитируемого сообщения
 */
@Getter
@Builder
@AllArgsConstructor
@Table("messages")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Message {

    @Id
    String id;
    String conversationId;
    String senderId;
    String content;
    String type;
    LocalDateTime createdAt;
    boolean isDeleted;
    String replyToId;
}
