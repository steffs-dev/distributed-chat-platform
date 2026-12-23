package ru.otus.java.advanced.graduation.chatapi.outbox;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.transaction.support.TransactionTemplate;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageCreatedEvent;
import ru.otus.java.advanced.graduation.chatapi.outbox.repository.OutboxRepository;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.config.TextConfig;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ApplicationModuleTest
@Import(TextConfig.class)
class OutboxModuleTest extends AbstractContainerTest {

    @Autowired OutboxRepository outbox;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired TransactionTemplate tx;

    @MockBean ParticipantChecker checker;
    @MockBean KafkaTemplate<String, String> kafkaTemplate;

    @Test
    @DisplayName("Событие сообщения пишется в outbox в той же транзакции, отправитель исключён")
    void writesOutbox() {
        when(checker.getParticipantIds("c-1")).thenReturn(List.of("u-1", "u-2"));

        tx.executeWithoutResult(s -> publisher.publishEvent(MessageCreatedEvent.builder()
                .messageId("m-1").conversationId("c-1").senderId("u-1")
                .senderNickname("Boss").content("hi")
                .createdAt(LocalDateTime.now()).type("TEXT").build()));

        assertThat(outbox.findAll()).singleElement().satisfies(e -> {
            assertThat(e.getAggregateId()).isEqualTo("m-1");
            assertThat(e.getStatus()).isEqualTo("PENDING");
            assertThat(e.getPayload()).contains("u-2");
        });
    }

    @Test
    @DisplayName("Кроме отправителя получателей нет — запись не создаётся")
    void skipsWhenOnlySender() {
        when(checker.getParticipantIds("c-2")).thenReturn(List.of("u-1"));

        tx.executeWithoutResult(s -> publisher.publishEvent(MessageCreatedEvent.builder()
                .messageId("m-2").conversationId("c-2").senderId("u-1")
                .createdAt(LocalDateTime.now()).type("TEXT").build()));

        assertThat(outbox.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Удаление публикуется в Kafka напрямую, минуя outbox")
    void deletePublishesToKafka() {
        tx.executeWithoutResult(s -> publisher.publishEvent(MessageDeletedEvent.builder()
                .messageId("m-del").conversationId("c-1").actorId("u-1")
                .recipientIds(List.of("u-1", "u-2")).build()));

        // onDeleteMessage — @ApplicationModuleListener: async + AFTER_COMMIT
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                verify(kafkaTemplate).send(
                        eq(AppConstants.ConversationTopics.DELETED_MESSAGE_TOPIC),
                        eq("m-del"), anyString()));
    }
}