package ru.otus.java.advanced.graduation.chatapi.conversation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import ru.otus.java.advanced.graduation.chatapi.conversation.api.ConversationSummary;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.Conversation;
import ru.otus.java.advanced.graduation.chatapi.conversation.model.ConversationParticipant;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.ConversationParticipantRepository;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.ConversationRepository;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.enums.ChatType;
import ru.otus.java.advanced.graduation.chatcommon.event.UserRegistrationEvent;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock ConversationRepository conversationRepository;
    @Mock ConversationParticipantRepository conversationParticipantRepository;
    @Mock KafkaTemplate<String, String> kafkaTemplate;
    @Mock UserManagementFacade userManagementFacade;

    ConversationService service;

    @BeforeEach
    void setUp() {
        TextTemplate tt = mock(TextTemplate.class);
        lenient().when(tt.format(anyString(), any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(tt.getClassifiedText(any(), anyString(), any(), any(), any())).thenReturn("log");
        service = new ConversationService(conversationRepository, conversationParticipantRepository,
                kafkaTemplate, userManagementFacade, tt);
    }

    private Conversation conv(String type, boolean active) {
        return Conversation.builder().id("c-1").type(type).isActive(active).build();
    }

    @Test
    @DisplayName("canWrite: не участник → false")
    void canWriteNotParticipant() {
        when(conversationParticipantRepository.findByConversationIdAndUserId("c-1", "u-1"))
                .thenReturn(Optional.empty());
        assertThat(service.canWrite("c-1", "u-1")).isFalse();
    }

    @Test
    @DisplayName("canWrite: чат неактивен → false")
    void canWriteInactive() {
        when(conversationParticipantRepository.findByConversationIdAndUserId("c-1", "u-1"))
                .thenReturn(Optional.of(ConversationParticipant.builder().build()));
        when(conversationRepository.findById("c-1")).thenReturn(Optional.of(conv("GROUP", false)));
        assertThat(service.canWrite("c-1", "u-1")).isFalse();
    }

    @Test
    @DisplayName("canWrite: broadcast + админ → true")
    void canWriteBroadcastAdmin() {
        when(conversationParticipantRepository.findByConversationIdAndUserId("c-1", "u-1"))
                .thenReturn(Optional.of(ConversationParticipant.builder().build()));
        when(conversationRepository.findById("c-1")).thenReturn(Optional.of(conv("BROADCAST", true)));
        when(userManagementFacade.isAdmin("u-1")).thenReturn(true);
        assertThat(service.canWrite("c-1", "u-1")).isTrue();
    }

    @Test
    @DisplayName("canWrite: broadcast + не админ → false")
    void canWriteBroadcastNonAdmin() {
        when(conversationParticipantRepository.findByConversationIdAndUserId("c-1", "u-1"))
                .thenReturn(Optional.of(ConversationParticipant.builder().build()));
        when(conversationRepository.findById("c-1")).thenReturn(Optional.of(conv("BROADCAST", true)));
        when(userManagementFacade.isAdmin("u-1")).thenReturn(false);
        assertThat(service.canWrite("c-1", "u-1")).isFalse();
    }

    @Test
    @DisplayName("canWrite: обычный чат + участник → true")
    void canWriteNormal() {
        when(conversationParticipantRepository.findByConversationIdAndUserId("c-1", "u-1"))
                .thenReturn(Optional.of(ConversationParticipant.builder().build()));
        when(conversationRepository.findById("c-1")).thenReturn(Optional.of(conv("GROUP", true)));
        assertThat(service.canWrite("c-1", "u-1")).isTrue();
    }

    @Test
    @DisplayName("isBroadcast: broadcast → true; обычный → false; отсутствует → false")
    void isBroadcastVariants() {
        when(conversationRepository.findById("b")).thenReturn(Optional.of(conv("BROADCAST", true)));
        when(conversationRepository.findById("g")).thenReturn(Optional.of(conv("GROUP", true)));
        when(conversationRepository.findById("x")).thenReturn(Optional.empty());

        assertThat(service.isBroadcast("b")).isTrue();
        assertThat(service.isBroadcast("g")).isFalse();
        assertThat(service.isBroadcast("x")).isFalse();
    }

    @Test
    @DisplayName("getConversationsForUser: чат уже существует → возврат без создания")
    void existingPrivateChat() {
        when(conversationParticipantRepository.findPrivateChatId("u-1", "u-2"))
                .thenReturn(Optional.of("c-1"));

        ConversationSummary s = service.getConversationsForUser("u-1", "u-2");

        assertThat(s.id()).isEqualTo("c-1");
        verify(conversationRepository, never())
                .insertConversation(any(), any(), any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    @DisplayName("getConversationsForUser: новый чат → insert + 2 участника + Kafka notify")
    void newPrivateChat() {
        when(conversationParticipantRepository.findPrivateChatId("u-1", "u-2"))
                .thenReturn(Optional.empty());

        ConversationSummary s = service.getConversationsForUser("u-1", "u-2");

        assertThat(s.id()).isNotNull();
        verify(conversationRepository).insertConversation(any(), eq(ChatType.PRIVATE.getType()),
                isNull(), isNull(), eq("u-1"), any(), eq(true), isNull());
        verify(conversationParticipantRepository, times(2)).insertParticipant(
                anyString(), anyString(), anyString(), any(), any());
        verify(kafkaTemplate).send(eq(AppConstants.ConversationTopics.NEW_CONVERSATION_TOPIC),
                eq("u-2"), anyString());
    }

    @Test
    @DisplayName("createGroupChat: null participants — только создатель")
    void createGroupNullParticipants() {
        ConversationSummary s = service.createGroupChat("u-1", "team", null);

        assertThat(s.name()).isEqualTo("team");
        verify(conversationParticipantRepository, times(1)).insertParticipant(
                anyString(), eq("u-1"), anyString(), any(), any());
    }

    @Test
    @DisplayName("createGroupChat: creator дублируется в participants — фильтруется")
    void createGroupFiltersCreatorAndDuplicates() {
        service.createGroupChat("u-1", "team", Arrays.asList("u-1", "u-2", "u-2", null));

        verify(conversationParticipantRepository, times(1)).insertParticipant(
                anyString(), eq("u-1"), anyString(), any(), any());    // только creator
        verify(conversationParticipantRepository, times(1)).insertParticipant(
                anyString(), eq("u-2"), anyString(), any(), any());    // u-2 один раз
    }

    @Test
    @DisplayName("getUserConversations: пусто → пустой список")
    void userConversationsEmpty() {
        when(conversationParticipantRepository.findConversationsByUserId("u-1")).thenReturn(List.of());
        assertThat(service.getUserConversations("u-1")).isEmpty();
    }

    @Test
    @DisplayName("getUserConversations: private → имя из nickname второго участника")
    void userConversationsPrivate() {
        Conversation c = Conversation.builder().id("c-1").type(ChatType.PRIVATE.getType()).build();
        when(conversationParticipantRepository.findConversationsByUserId("u-1")).thenReturn(List.of(c));
        when(conversationParticipantRepository.findOtherParticipantNicknames(List.of("c-1"), "u-1"))
                .thenReturn(List.of(new ru.otus.java.advanced.graduation.chatapi.conversation.dto
                        .ConversationNicknameDto("c-1", "Bob")));

        List<ConversationSummary> result = service.getUserConversations("u-1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Bob");
    }

    @Test
    @DisplayName("getUserConversations: group → имя из conversation.name")
    void userConversationsGroup() {
        Conversation c = Conversation.builder().id("c-1").type(ChatType.GROUP.getType()).name("team").build();
        when(conversationParticipantRepository.findConversationsByUserId("u-1")).thenReturn(List.of(c));

        List<ConversationSummary> result = service.getUserConversations("u-1");

        assertThat(result.get(0).name()).isEqualTo("team");
    }

    @Test
    @DisplayName("insertParticipant(UserRegistrationEvent) → системный чат")
    void insertParticipantFromEvent() {
        UserRegistrationEvent ev = new UserRegistrationEvent("u-1", "boss", LocalDateTime.now());

        service.insertParticipant(ev);

        verify(conversationParticipantRepository).insertParticipant(
                anyString(), eq("u-1"), anyString(), any(), any());
    }

    @Test
    @DisplayName("notify: падение Kafka не пробрасывается")
    void notifyFailureSwallowed() {
        when(conversationParticipantRepository.findPrivateChatId("u-1", "u-2"))
                .thenReturn(Optional.empty());
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("kafka down"));

        ConversationSummary s = service.getConversationsForUser("u-1", "u-2");
        assertThat(s).isNotNull();
    }
}