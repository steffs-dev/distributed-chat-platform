package ru.otus.java.advanced.graduation.chatgateway.kafka;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MessageRejectedConsumerTest {

    private SessionRegistry registry;
    private MessageRejectedConsumer consumer;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        registry = mock(SessionRegistry.class);
        consumer = new MessageRejectedConsumer(registry, new TextTemplate(ms));
    }

    @Test
    @DisplayName("Отклонение уходит пользователю с локальной сессией")
    void deliversToLocalUser() {
        when(registry.hasLocalSession("u-1")).thenReturn(true);

        consumer.onRejected("""
                {"messageId":"m-1","userId":"u-1","reason":"RATE_LIMIT"}
                """);

        verify(registry).deliver(eq("u-1"), contains("MESSAGE_REJECTED"));
        verify(registry).deliver(eq("u-1"), contains("RATE_LIMIT"));
    }

    @Test
    @DisplayName("Отклонение не доставляется, если получателя нет локально")
    void skipsRemoteUsers() {
        when(registry.hasLocalSession("u-2")).thenReturn(false);

        consumer.onRejected("""
                {"messageId":"m-1","userId":"u-2","reason":"RATE_LIMIT"}
                """);

        verify(registry, never()).deliver(anyString(), anyString());
    }

    @Test
    @DisplayName("Битый JSON не роняет консьюмер")
    void swallowsBrokenJson() {
        consumer.onRejected("not-json");
        verifyNoInteractions(registry);
    }
}