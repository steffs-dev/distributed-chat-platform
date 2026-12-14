package ru.otus.java.advanced.graduation.chatgateway.kafka;

import org.junit.jupiter.api.*;
import org.springframework.context.support.ResourceBundleMessageSource;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MessageDeletedConsumerTest {

    private SessionRegistry registry;
    private MessageDeletedConsumer consumer;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        registry = mock(SessionRegistry.class);
        consumer = new MessageDeletedConsumer(registry, new TextTemplate(ms));
    }

    @Test
    @DisplayName("Событие уходит только участникам с локальной сессией")
    void deliversToLocalsOnly() {
        when(registry.hasLocalSession("u-1")).thenReturn(true);
        when(registry.hasLocalSession("u-2")).thenReturn(false);

        consumer.onDeleted("""
                {"messageId":"m-1","conversationId":"c-1","actorId":"u-1",
                 "recipientIds":["u-1","u-2"]}
                """);

        verify(registry).deliver(eq("u-1"), contains("MESSAGE_DELETED"));
        verify(registry, never()).deliver(eq("u-2"), anyString());
    }

    @Test
    @DisplayName("Событие старого формата без recipientIds не роняет консьюмер")
    void toleratesMissingRecipients() {
        consumer.onDeleted("""
                {"messageId":"m-1","conversationId":"c-1","actorId":"u-1"}
                """);

        verify(registry, never()).deliver(anyString(), anyString());
    }

    @Test
    void brokenJsonIsSwallowed() {
        consumer.onDeleted("not-json");
        verifyNoInteractions(registry);
    }
}