package ru.otus.java.advanced.graduation.chatapi.conversation.service;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.Conversation;
import ru.otus.java.advanced.graduation.chatapi.conversation.dto.ConversationNicknameDto;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.ConversationParticipant;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.ConversationSummary;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.ConversationParticipantRepository;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.ConversationRepository;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.enums.ChatType;
import ru.otus.java.advanced.graduation.chatcommon.enums.ConversationRoles;
import ru.otus.java.advanced.graduation.chatcommon.event.NewConversationEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.UserRegistrationEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Сервис бесед: создание личных и групповых чатов, список бесед
 * пользователя, проверка участия и прав на отправку сообщений.
 *
 * <p>Реализует {@link ParticipantChecker} — контракт, по которому другие
 * модули проверяют участников бесед и право писать в них. О создании
 * беседы участники уведомляются событием {@link NewConversationEvent}
 * в Kafka (топик {@code chat.new-conversation}); сбой уведомления
 * логируется и не прерывает создание беседы.
 */
@Slf4j
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ConversationService implements ParticipantChecker {

    ConversationRepository conversationRepository;
    ConversationParticipantRepository conversationParticipantRepository;
    KafkaTemplate<String, String> kafkaTemplate;
    UserManagementFacade userManagementFacade;
    TextTemplate textTemplate;

    /**
     * Проверяет, является ли пользователь участником беседы.
     *
     * @param conversationId идентификатор беседы
     * @param participantId  идентификатор пользователя
     * @return {@code true}, если запись участника найдена
     */
    @Override
    public boolean isParticipant(String conversationId, String participantId) {
        return conversationParticipantRepository.findByConversationIdAndUserId(
                conversationId, participantId).isPresent();
    }

    /**
     * Возвращает идентификаторы всех участников беседы.
     *
     * @param conversationId идентификатор беседы
     * @return идентификаторы участников (пустой список, если участников нет
     * или беседа не существует)
     */
    @Override
    public List<String> getParticipantIds(String conversationId) {
        return conversationParticipantRepository.findByConversationId(conversationId)
                .stream().map(ConversationParticipant::getUserId)
                .toList();
    }

    /**
     * Проверяет, может ли пользователь отправлять сообщения в беседу.
     *
     * <p>Писать могут только участники активной существующей беседы;
     * в рассылке ({@code BROADCAST}) — только администраторы.
     *
     * @param conversationId идентификатор беседы
     * @param participantId  идентификатор пользователя
     * @return {@code true}, если пользователь является участником, беседа
     * существует и активна, а для рассылки пользователь — администратор
     */
    @Override
    public boolean canWrite(String conversationId, String participantId) {
        if (!isParticipant(conversationId, participantId)) {
            return false;
        }

        Conversation conversation = conversationRepository.findById(conversationId).orElse(null);
        if (conversation == null || !conversation.isActive()) {
            return false;
        }

        if (ChatType.BROADCAST.getType().equals(conversation.getType())) {
            return userManagementFacade.isAdmin(participantId);
        }
        return true;
    }

    /**
     * Проверяет, является ли беседа рассылкой ({@code BROADCAST}).
     *
     * @param conversationId идентификатор беседы
     * @return {@code true}, если беседа существует и её тип — {@code BROADCAST}
     */
    @Override
    public boolean isBroadcast(String conversationId) {
        return conversationRepository.findById(conversationId)
                .map(c -> ChatType.BROADCAST.getType().equals(c.getType()))
                .orElse(false);
    }

    /**
     * Обновляет время последнего сообщения беседы.
     *
     * @param conversationId идентификатор беседы
     * @param lastMessageAt  дата и время последнего сообщения
     */
    public void updateLastMessageAt(String conversationId, LocalDateTime lastMessageAt) {
        conversationRepository.updateLastMessageAt(conversationId, lastMessageAt);
    }

    /**
     * Добавляет нового пользователя в системный чат при регистрации.
     *
     * <p>Участник добавляется с ролью {@code MEMBER}; время вступления —
     * дата и время регистрации из события, отметка о прочтении — текущий момент.
     *
     * @param event событие регистрации пользователя
     */
    @Transactional
    public void insertParticipant(UserRegistrationEvent event) {
        conversationParticipantRepository.insertParticipant(
                AppConstants.Defaults.SYSTEM_CHAT_ID,
                event.userId(),
                ConversationRoles.MEMBER.getDescription(),
                event.createdAt(),
                LocalDateTime.now()
        );
    }

    /**
     * Добавляет участника в беседу, если такой записи ещё нет.
     *
     * @param conversationId идентификатор беседы
     * @param userId         идентификатор добавляемого пользователя
     * @param role           роль участника: значение {@code ConversationRoles}
     *                       ({@code OWNER} или {@code MEMBER})
     * @param joinedAt       дата и время вступления в беседу
     * @param lastReadAt     дата и время, до которого участник прочитал сообщения
     */
    @Transactional
    public void insertParticipant(String conversationId, String userId, String role,
                                  LocalDateTime joinedAt, LocalDateTime lastReadAt) {
        conversationParticipantRepository.insertParticipant(
                conversationId, userId, role, joinedAt, lastReadAt);

    }

    /**
     * Открывает личный чат между двумя пользователями, создавая его при необходимости.
     *
     * <p>Если личный ({@code PRIVATE}) чат между пользователями уже существует,
     * возвращается он. Иначе создаётся новый чат, оба пользователя добавляются
     * с ролью {@code OWNER}, а второй пользователь уведомляется о новой беседе.
     *
     * @param user1Id идентификатор инициатора чата (владелец новой беседы)
     * @param user2Id идентификатор собеседника (ему отправляется уведомление)
     * @return краткое представление личного чата: существующего или только что созданного
     */
    @Transactional
    public ConversationSummary getConversationsForUser(String user1Id, String user2Id) {
        Optional<String> privateChatId = conversationParticipantRepository.findPrivateChatId(user1Id, user2Id);

        if (privateChatId.isPresent()) {
            return ConversationSummary.builder()
                    .id(privateChatId.get())
                    .name(AppConstants.Defaults.PRIVATE_CHAT_NAME)
                    .type(ChatType.PRIVATE.getType())
                    .build();
        }

        String chatId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        conversationRepository.insertConversation(chatId, ChatType.PRIVATE.getType(),
                null, null, user1Id, now, true, null);

        insertParticipant(chatId, user1Id, ConversationRoles.OWNER.getDescription(), now, now);
        insertParticipant(chatId, user2Id, ConversationRoles.OWNER.getDescription(), now, now);

        notify(user2Id, NewConversationEvent.builder()
                .conversationId(chatId)
                .conversationName(AppConstants.Defaults.PRIVATE_CHAT_NAME)
                .conversationType(ChatType.PRIVATE.getType())
                .creatorId(user1Id)
                .build()
        );

        return ConversationSummary.builder()
                .id(chatId)
                .name(AppConstants.Defaults.PRIVATE_CHAT_NAME)
                .type(ChatType.PRIVATE.getType())
                .build();
    }

    /**
     * Создаёт групповой чат.
     *
     * <p>Создатель добавляется с ролью {@code OWNER}; остальные участники —
     * с ролью {@code MEMBER}. Из {@code participantIds} исключаются
     * {@code null} и идентификатор создателя, дубликаты схлопываются;
     * каждый участник уведомляется о новой беседе.
     *
     * @param creatorId      идентификатор создателя группы
     * @param name           название группы
     * @param participantIds идентификаторы остальных участников;
     *                       {@code null} трактуется как пустой список
     * @return краткое представление созданного группового чата
     */
    @Transactional
    public ConversationSummary createGroupChat(String creatorId, String name, List<String> participantIds) {

        String chatId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        conversationRepository.insertConversation(
                chatId, ChatType.GROUP.getType(), name, null,
                creatorId, now, true, null);

        conversationParticipantRepository.insertParticipant(
                chatId, creatorId, ConversationRoles.OWNER.getDescription(), now, now);

        NewConversationEvent event = NewConversationEvent.builder()
                .conversationId(chatId)
                .conversationName(name)
                .conversationType(ChatType.GROUP.getType())
                .creatorId(creatorId)
                .build();

        List<String> members = participantIds == null ? List.of()
                : participantIds.stream()
                .filter(id -> id != null && !id.equals(creatorId))
                .distinct()
                .toList();

        members.forEach(id -> {
                    conversationParticipantRepository.insertParticipant(
                            chatId, id, ConversationRoles.MEMBER.getDescription(), now, now);
                    notify(id, event);
                }
        );

        return ConversationSummary.builder()
                .id(chatId)
                .name(name)
                .type(ChatType.GROUP.getType())
                .build();
    }

    /**
     * Возвращает список активных бесед пользователя для отображения.
     *
     * <p>Используется в том числе для нейминга чатов: для личных чатов
     * отображаемое имя — никнейм собеседника (если не найден, подставляется
     * «Неизвестный собеседник»), для остальных — собственное имя беседы.
     * Порядок — по времени последнего сообщения (новые сверху).
     *
     * @param userId идентификатор пользователя
     * @return краткие представления бесед пользователя (пустой список,
     * если бесед ещё нет)
     */
    @Transactional(readOnly = true)
    public List<ConversationSummary> getUserConversations(String userId) {
        List<Conversation> conversations = conversationParticipantRepository
                .findConversationsByUserId(userId);

        if (conversations.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> privateChatIds = conversations.stream()
                .filter(c -> ChatType.PRIVATE.getType().equals(c.getType()))
                .map(Conversation::getId)
                .toList();

        Map<String, String> chatIdToNickname = Collections.emptyMap();
        if (!privateChatIds.isEmpty()) {
            List<ConversationNicknameDto> dto = conversationParticipantRepository
                    .findOtherParticipantNicknames(privateChatIds, userId);

            chatIdToNickname = dto.stream()
                    .collect(Collectors.toMap(
                            ConversationNicknameDto::conversationId,
                            ConversationNicknameDto::nickname
                    ));
        }

        final Map<String, String> nicknameMap = chatIdToNickname;

        return conversations.stream()
                .map(c -> {
                    String displayName = c.getName();
                    if (ChatType.PRIVATE.getType().equals(c.getType())) {
                        displayName = nicknameMap.getOrDefault(c.getId(),
                                AppConstants.Defaults.UNKNOWN_NAME);
                    }
                    return ConversationSummary.builder()
                            .id(c.getId())
                            .name(displayName)
                            .type(c.getType())
                            .build();

                }).toList();
    }

    /**
     * Уведомляет пользователя о новой беседе через Kafka.
     *
     * <p>Событие сериализуется в JSON и отправляется в топик
     * {@code chat.new-conversation} с ключом {@code userId}. Ошибка
     * сериализации или отправки логируется и поглощается: создание
     * беседы из-за уведомления не прерывается.
     *
     * @param userId идентификатор пользователя-получателя уведомления
     * @param event  событие о новой беседе
     */
    private void notify(String userId, NewConversationEvent event) {
        try {
            String json = JsonUtil.toJson(event);

            kafkaTemplate.send(AppConstants.ConversationTopics.NEW_CONVERSATION_TOPIC,
                    userId, json);
        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(getClass(), "notification.failure",
                    TextTemplate.LogType.ERROR,
                    userId, e.getMessage()));
        }
    }
}
