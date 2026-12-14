package ru.otus.java.advanced.graduation.chatapi.message.api;

import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;

import java.util.List;

/**
 * Сервис сообщений: обработка входящих сообщений, история беседы,
 * регистрация загруженных сообщений и удаление сообщений.
 */
public interface MessageService {

    /**
     * Обрабатывает входящее текстовое сообщение: проверяет права доступа,
     * валидирует контент, сохраняет сообщение и публикует событие {@link MessageCreatedEvent}.
     *
     * @param dto данные входящего сообщения
     * @throws AccessDeniedException    если отправитель не может писать в беседу
     * @throws IllegalArgumentException если идентификатор сообщения некорректен,
     *                                  контент пуст или превышает лимит длины
     */
    void handle(IncomingMessageDto dto);

    /**
     * Возвращает последние сообщения беседы (от новых к старым).
     *
     * @param conversationId идентификатор беседы
     * @param limit          максимальное количество сообщений
     * @return список {@link MessageDto}, пустой список, если истории нет
     */
    List<MessageDto> history(String conversationId, int limit);

    /**
     * Регистрирует сообщение с загруженным вложением: сохраняет файл,
     * создаёт сообщение в транзакции и публикует {@link MessageCreatedEvent}.
     *
     * @param conversationId идентификатор беседы
     * @param senderId       идентификатор отправителя
     * @param caption        подпись к файлу; {@code null} трактуется как пустая строка
     * @param replyToId      идентификатор цитируемого сообщения; {@code null}/пустое — без цитаты
     * @param file           загружаемый файл
     * @return созданное {@link MessageDto} с вложением
     * @throws AccessDeniedException    если отправитель не является участником беседы
     * @throws IllegalArgumentException если файл пуст, превышает размер или тип не разрешён
     * @throws IllegalStateException    если не удалось сохранить файл или записать сообщение
     */
    MessageDto registerUploadedMessage(String conversationId, String senderId,
                                       String caption, String replyToId, MultipartFile file);

    /**
     * Мягко удаляет сообщение и публикует событие удаления.
     *
     * @param messageId идентификатор сообщения
     * @param actorId   идентификатор действующего лица
     * @param admin     {@code true}, если действие выполняется администратором
     * @throws IllegalArgumentException если сообщение не найдено
     * @throws AccessDeniedException    если лицо не является автором и не администратором
     */
    void deleteMessage(String messageId, String actorId, boolean admin);

}
