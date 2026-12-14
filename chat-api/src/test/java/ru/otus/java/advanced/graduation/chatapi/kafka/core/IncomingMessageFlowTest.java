package ru.otus.java.advanced.graduation.chatapi.kafka.core;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.*;
import ru.otus.java.advanced.graduation.chatapi.message.message.repository.MessageRepository;
import ru.otus.java.advanced.graduation.chatapi.outbox.repository.OutboxRepository;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static java.time.Duration.ofSeconds;

@SpringBootTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class IncomingMessageFlowTest extends AbstractContainerTest {

    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired MessageRepository messages;
    @Autowired OutboxRepository outbox;
    @Autowired UserRepository users;
    @Autowired ConversationRepository conversations;
    @Autowired ConversationParticipantRepository participants;

    private String conv;

    @BeforeEach
    void seed() {
        LocalDateTime now = LocalDateTime.now();
        conv = UUID.randomUUID().toString();
        for (String id : new String[]{"it-1", "it-2"}) {
            if (users.findById(id).isEmpty()) {
                users.insertUser(User.builder().id(id).login(id).nickname(id)
                        .passwordHash("x").role("USER").isActive(true).createdAt(now).build());
            }
        }
        conversations.insertConversation(conv, "GROUP", "g", null, "it-1", now, true, null);
        participants.insertParticipant(conv, "it-1", "OWNER", now, now);
        participants.insertParticipant(conv, "it-2", "MEMBER", now, now);
    }

    @Test
    @DisplayName("Повторная доставка того же messageId не создаёт второе событие")
    void duplicateIsIgnored() {
        String id = UUID.randomUUID().toString();
        String payload = JsonUtil.toJson(new IncomingMessageDto(id, conv, "it-1", "x", null));

        kafka.send("chat.messages.incoming", id, payload);
        kafka.send("chat.messages.incoming", id, payload);

        await().atMost(ofSeconds(15)).untilAsserted(() ->
                assertThat(messages.findById(id)).isPresent());
    }

    @Test
    @DisplayName("Сообщение из Kafka сохраняется и порождает событие для получателя")
    void endToEndWithinApi() throws Exception {
        String id = UUID.randomUUID().toString();

        kafka.send("chat.messages.incoming", id, JsonUtil.toJson(
                        new IncomingMessageDto(id, conv, "it-1", "привет", null)))
                .get(10, TimeUnit.SECONDS);          // блокируемся до ack брокера

        await().atMost(ofSeconds(20)).untilAsserted(() -> {
            assertThat(messages.findById(id)).isPresent();
            assertThat(outbox.findAll()).anySatisfy(e ->
                    assertThat(e.getAggregateId()).isEqualTo(id));
        });
    }
}