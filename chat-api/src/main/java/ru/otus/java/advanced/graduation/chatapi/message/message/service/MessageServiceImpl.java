package ru.otus.java.advanced.graduation.chatapi.message.message.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.service.AttachmentService;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageCreatedEvent;
import ru.otus.java.advanced.graduation.chatapi.message.message.model.Message;
import ru.otus.java.advanced.graduation.chatapi.message.message.repository.MessageRepository;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.AttachmentDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.ReplyPreview;
import ru.otus.java.advanced.graduation.chatcommon.enums.MessageType;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Реализация {@link MessageService}.
 * Обрабатывает входящие сообщения, историю бесед, загрузку вложений
 * и удаление сообщений с публикацией событий.
 */
@Slf4j
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MessageServiceImpl implements MessageService {

    MessageRepository messageRepository;
    AttachmentService attachmentService;
    ParticipantChecker participantChecker;
    ApplicationEventPublisher eventPublisher;
    UserInfoFacade userInfoFacade;
    TextTemplate textTemplate;
    ValidationProperties validation;
    TransactionTemplate transactionTemplate;

    /**
     * Обрабатывает входящее текстовое сообщение: проверяет права доступа,
     * валидирует контент, сохраняет сообщение и публикует событие {@link MessageCreatedEvent}.
     *
     * @param dto данные входящего сообщения
     * @throws AccessDeniedException    если отправитель не может писать в беседу
     * @throws IllegalArgumentException если идентификатор сообщения некорректен,
     *                                  контент пуст или превышает лимит длины
     */
    @Transactional
    public void handle(IncomingMessageDto dto) {
        log.info(textTemplate.getClassifiedText(
                getClass(), "message.process.start", TextTemplate.LogType.INFO,
                dto.conversationId(), dto.senderId()));
        UUID.fromString(dto.messageId());

        LocalDateTime now = LocalDateTime.now();

        boolean isBroadcast = participantChecker.isBroadcast(dto.conversationId());
        boolean isParticipant = participantChecker.canWrite(dto.conversationId(), dto.senderId());
        log.info(textTemplate.getClassifiedText(
                getClass(), "message.sender.validation.result",
                TextTemplate.LogType.INFO,
                isParticipant));

        if (!isParticipant) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "message.sender.validation.refused",
                    TextTemplate.LogType.INFO,
                    dto.senderId(), dto.conversationId()));
            throw new AccessDeniedException(isBroadcast
                    ? textTemplate.format("exception.admin.only")
                    : textTemplate.format("exception.chat.access"));
        }

        String content = dto.content() == null ? "" : dto.content().trim();
        if (content.isEmpty() || content.length() > validation.messageMax()) {
            throw new IllegalArgumentException(
                    textTemplate.format("exception.invalid.content",
                            validation.messageMax()));
        }

        String replyToId = dto.replyTo();
        if (replyToId == null || replyToId.isBlank()
                || !messageRepository.existsInConversation(replyToId, dto.conversationId())) {
            replyToId = null;
        }

        ReplyPreview reply = resolveReply(replyToId, dto.conversationId());
        String type = isBroadcast ? MessageType.SYSTEM.getType() : MessageType.TEXT.getType();
        int inserted = messageRepository.insertReply(
                dto.messageId(),
                dto.conversationId(),
                dto.senderId(),
                content,
                type,
                now,
                reply == null ? null : reply.id()
        );
        log.info(textTemplate.getClassifiedText(
                getClass(), "message.save.result", TextTemplate.LogType.INFO,
                inserted));

        if (inserted == 0) {
            log.warn(textTemplate.getClassifiedText(
                    getClass(), "message.save.duplicate", TextTemplate.LogType.WARN,
                    dto.messageId()));
            return;
        }

        String senderNickname = userInfoFacade.getNicknameByUserId(dto.senderId());

        log.info(textTemplate.getClassifiedText(
                getClass(), "message.event.publication", TextTemplate.LogType.INFO));
        eventPublisher.publishEvent(
                MessageCreatedEvent.builder()
                        .messageId(dto.messageId())
                        .conversationId(dto.conversationId())
                        .senderId(dto.senderId())
                        .senderNickname(senderNickname)
                        .content(dto.content())
                        .type(type)
                        .createdAt(now)
                        .replyTo(reply)
                        .build()
        );
    }

    /**
     * Возвращает последние сообщения беседы (от новых к старым).
     *
     * @param conversationId идентификатор беседы
     * @param limit          максимальное количество сообщений
     * @return список {@link MessageDto}, пустой список, если истории нет
     */
    @Transactional(readOnly = true)
    public List<MessageDto> history(String conversationId, int limit) {
        List<Message> messages = messageRepository.findLast(conversationId,
                Math.min(limit, Integer.parseInt(AppConstants.Defaults.HISTORY_LIMIT)));

        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> messageIds = messages.stream().map(Message::getId).toList();

        Map<String, Attachment> attachmentByMessage =
                attachmentService.findByMessageIds(messageIds).stream()
                        .collect(Collectors.toMap(
                                Attachment::getMessageId, a -> a,
                                (a, b) -> a)
                        );

        List<String> replyToIds = messages.stream().map(Message::getReplyToId)
                .filter(Objects::nonNull).distinct().toList();


        Map<String, Message> replyToMessages = replyToIds.isEmpty() ? Collections.emptyMap()
                : messageRepository.findByIds(replyToIds).stream()
                .collect(Collectors.toMap(Message::getId, a -> a, (a, b) -> a));

        Map<String, Attachment> attachmentByReplyTo = replyToIds.isEmpty() ? Collections.emptyMap()
                : attachmentService.findByMessageIds(replyToIds).stream()
                .collect(Collectors.toMap(
                        Attachment::getMessageId, a -> a,
                        (a, b) -> a)
                );

        return messages.stream().map(m -> {
            Message msg = m.getReplyToId() == null ? null : replyToMessages.get(m.getReplyToId());
            ReplyPreview reply = (msg == null || msg.isDeleted()) ? null
                    : ReplyPreview.builder()
                    .id(msg.getId())
                    .senderId(msg.getSenderId())
                    .senderNickname(userInfoFacade.getNicknameByUserId(msg.getSenderId()))
                    .content(msg.getContent())
                    .kind(msg.getType())
                    .attachmentId(attachmentByReplyTo.containsKey(msg.getId()) ? attachmentByReplyTo.get(msg.getId()).getId() : null)
                    .thumbUrl(attachmentByReplyTo.containsKey(msg.getId()) ?
                            ("/api/v1/attachments/" + attachmentByReplyTo.get(msg.getId()).getId() + "/thumb") : null)
                    .build();
            return MessageDto.builder()
                    .id(m.getId())
                    .conversationId(m.getConversationId())
                    .senderId(m.getSenderId())
                    .senderNickname(userInfoFacade.getNicknameByUserId(m.getSenderId()))
                    .content(m.getContent()).createdAt(m.getCreatedAt()).type(m.getType())
                    .attachment(toAttachmentDto(attachmentByMessage.get(m.getId())))
                    .replyTo(reply).build();
        }).toList();
    }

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
    public MessageDto registerUploadedMessage(String conversationId, String senderId,
                                              String caption, String replyToId,
                                              MultipartFile file) {

        LocalDateTime now = LocalDateTime.now();
        String text = caption == null ? "" : caption.trim();
        Attachment attachment = attachmentService.upload(conversationId, senderId, file);

        try {
            return transactionTemplate.execute(status -> {
                ReplyPreview reply = resolveReply(replyToId, conversationId);
                int inserted = messageRepository.insertReply(
                        attachment.getMessageId(),
                        conversationId,
                        senderId,
                        text,
                        attachment.getKind(),
                        now,
                        reply == null ? null : reply.id()
                );


                if (inserted == 0) {
                    throw new IllegalStateException(textTemplate.format(
                            "message.save.duplicate",
                            attachment.getMessageId()));
                }
                attachmentService.insertAttachment(attachment);

                String senderNickname = userInfoFacade.getNicknameByUserId(senderId);
                AttachmentDto dto = toAttachmentDto(attachment);

                eventPublisher.publishEvent(MessageCreatedEvent.builder()
                        .messageId(attachment.getMessageId())
                        .conversationId(conversationId)
                        .senderId(senderId)
                        .senderNickname(senderNickname)
                        .content(text)
                        .createdAt(now)
                        .type(attachment.getKind())
                        .replyTo(reply)
                        .attachment(dto)
                        .build()
                );
                log.info(textTemplate.getClassifiedText(
                        getClass(), "file.success.save", TextTemplate.LogType.INFO,
                        attachment.getId(), attachment.getMessageId()));

                return MessageDto.builder()
                        .id(attachment.getMessageId())
                        .conversationId(conversationId)
                        .senderId(senderId)
                        .senderNickname(senderNickname)
                        .content(text)
                        .createdAt(now)
                        .type(attachment.getKind())
                        .attachment(dto)
                        .build();
            });
        } catch (RuntimeException e) {
            attachmentService.delete(attachment);
            throw e;
        }
    }

    private AttachmentDto toAttachmentDto(Attachment attachment) {
        if (attachment == null) return null;
        return AttachmentDto.builder()
                .id(attachment.getId())
                .fileName(attachment.getFileName())
                .contentType(attachment.getContentType())
                .size(attachment.getSizeBytes())
                .kind(attachment.getKind())
                .url("/api/v1/attachments/" + attachment.getId())
                .thumbUrl(attachment.getThumbPath() == null ? null : "/api/v1/attachments/" +
                        attachment.getId() + "/thumb")
                .build();
    }

    /**
     * Мягко удаляет сообщение и публикует событие удаления.
     *
     * @param messageId идентификатор сообщения
     * @param actorId   идентификатор действующего лица
     * @param admin     {@code true}, если действие выполняется администратором
     * @throws IllegalArgumentException если сообщение не найдено
     * @throws AccessDeniedException    если лицо не является автором и не администратором
     */
    @Transactional
    public void deleteMessage(String messageId, String actorId, boolean admin) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException(
                        textTemplate.format("exception.message.not-found")
                ));

        if (!admin && !message.getSenderId().equals(actorId)) {
            log.warn(textTemplate.getClassifiedText(
                    getClass(), "message.delete.fail",
                    TextTemplate.LogType.WARN,
                    messageId, message.getSenderId(), actorId, admin));
            throw new AccessDeniedException(
                    textTemplate.format("exception.message.access.delete"));
        }

        messageRepository.softDelete(messageId);

        eventPublisher.publishEvent(MessageDeletedEvent.builder()
                .messageId(messageId)
                .conversationId(message.getConversationId())
                .actorId(actorId)
                .recipientIds(participantChecker.getParticipantIds(message.getConversationId()))
                .build()
        );
    }

    private ReplyPreview resolveReply(String replyToId, String conversationId) {
        if (replyToId == null || replyToId.isBlank()) return null;
        return messageRepository.findById(replyToId)
                .filter(m -> m.getConversationId().equals(conversationId) && !m.isDeleted())
                .map(m -> {
                    Optional<Attachment> attachmentId = attachmentService.findByMessageId(m.getId());
                    return ReplyPreview.builder()
                            .id(m.getId()).senderId(m.getSenderId())
                            .senderNickname(userInfoFacade.getNicknameByUserId(m.getSenderId()))
                            .content(m.getContent()).kind(m.getType())
                            .attachmentId(attachmentId.map(Attachment::getId).orElse(null))
                            .thumbUrl(attachmentId
                                    .filter(att -> att.getThumbPath() != null)
                                    .map(att -> "/api/v1/attachments/" + att.getId() + "/thumb")
                                    .orElse(null))
                            .build();
                })
                .orElse(null);
    }
}
