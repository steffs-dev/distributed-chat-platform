package ru.otus.java.advanced.graduation.chatapi.conversation;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.*;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class ConversationParticipantRepositoryTest extends AbstractContainerTest {
    @Autowired ConversationParticipantRepository participants;
    @Autowired ConversationRepository conversations;
    @Autowired UserRepository users;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 28, 12, 0);

    @BeforeEach
    void seed() {
        for (String id : new String[]{"pu-1", "pu-2", "pu-3"}) {
            users.insertUser(User.builder().id(id).login(id).nickname(id.toUpperCase())
                    .passwordHash("x").role("USER").isActive(true).createdAt(now).build());
        }
        conversations.insertConversation("pc-1", "PRIVATE", null, null, "pu-1", now, true, null);
        conversations.insertConversation("pc-2", "GROUP", "team", null, "pu-1", now, true, now);
    }

    @Test
    @DisplayName("Повторное добавление участника идемпотентно (ON CONFLICT DO NOTHING)")
    void idempotentParticipant() {
        participants.insertParticipant("pc-2", "pu-2", "MEMBER", now, now);
        assertThatCode(() -> participants.insertParticipant("pc-2", "pu-2", "MEMBER", now, now))
                .doesNotThrowAnyException();

        assertThat(participants.findByConversationId("pc-2")).hasSize(1);
    }

    @Test
    void findPrivateChatForPair() {
        participants.insertParticipant("pc-1", "pu-1", "OWNER", now, now);
        participants.insertParticipant("pc-1", "pu-2", "OWNER", now, now);

        assertThat(participants.findPrivateChatId("pu-1", "pu-2")).contains("pc-1");
        assertThat(participants.findPrivateChatId("pu-2", "pu-1")).contains("pc-1");
        assertThat(participants.findPrivateChatId("pu-1", "pu-3")).isEmpty();
    }

    @Test
    @DisplayName("Список чатов: свежие по last_message_at вперёд, NULL — в конец")
    void ordering() {
        participants.insertParticipant("pc-1", "pu-1", "OWNER", now, now);
        participants.insertParticipant("pc-2", "pu-1", "OWNER", now, now);

        assertThat(participants.findConversationsByUserId("pu-1"))
                .extracting("id").containsExactly("pc-2", "pc-1");
    }

    @Test
    void otherParticipantNicknames() {
        participants.insertParticipant("pc-1", "pu-1", "OWNER", now, now);
        participants.insertParticipant("pc-1", "pu-2", "OWNER", now, now);

        assertThat(participants.findOtherParticipantNicknames(java.util.List.of("pc-1"), "pu-1"))
                .singleElement()
                .satisfies(dto -> {
                    assertThat(dto.conversationId()).isEqualTo("pc-1");
                    assertThat(dto.nickname()).isEqualTo("PU-2");
                });
    }
}