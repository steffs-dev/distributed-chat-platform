package ru.otus.java.advanced.graduation.chatgateway.kafka;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NewConversationConsumerTest {

    private SessionRegistry registry;
    private NewConversationConsumer consumer;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        registry = mock(SessionRegistry.class);
        consumer = new NewConversationConsumer(registry, new TextTemplate(ms));
    }

    @Test
    @DisplayName("Событие о новом чате доставляется по userId из ключа")
    void deliversByKey() {
        consumer.onEvent("{\"conversationId\":\"c-1\"}", "u-1");

        verify(registry).deliver("u-1", "{\"conversationId\":\"c-1\"}");
    }

    @Test
    @DisplayName("Ошибка доставки логируется и не роняет консьюмер")
    void handlesDeliveryError() {
        doThrow(new RuntimeException("boom"))
                .when(registry).deliver(anyString(), anyString());

        // не должно бросить
        consumer.onEvent("{}", "u-1");

        verify(registry).deliver("u-1", "{}");
    }
}