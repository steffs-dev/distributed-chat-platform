package ru.otus.java.advanced.graduation.chatapi.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Тело запроса на создание группового чата.
 *
 * <p>Валидация выполняется аннотациями Bean Validation при обработке
 * запроса контроллером; нарушения дают ответ 400.
 *
 * @param groupName      название группы: непустое и не длиннее 255 символов
 * @param participantIds непустой список идентификаторов участников без
 *                       пустых значений; создатель добавляется автоматически
 *                       и исключается из этого списка на стороне сервиса
 */
public record CreateGroupChatRequest(
        @NotBlank(message = "Введите название группы")
        @Size(max = 255, message = "Название группы длиннее 255 символов")
        String groupName,

        @NotEmpty(message = "Выберите хотя бы одного участника")
        List<@NotBlank(message = "Идентификатор участника не может быть пустым") String> participantIds
) {
}
