package ru.otus.java.advanced.graduation.chatapi.kafka.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncomingMessageConsumerTest {

    @Mock KafkaTemplate<String, String> kafka;
    @Mock MessageService messageService;

    IncomingMessageConsumer consumer;

    @BeforeEach
    void setUp() {
        TextTemplate tt = mock(TextTemplate.class);
        lenient().when(tt.getClassifiedText(any(), anyString(), any(), any())).thenReturn("log");
        lenient().when(tt.getClassifiedText(any(), anyString(), any(), any(), any())).thenReturn("log");
        consumer = new IncomingMessageConsumer(kafka, messageService, tt);
    }

    @Test
    @DisplayName("успех: handle вызывается без публикации rejected")
    void success() throws Exception {
        String payload = """
                {"messageId":"550e8400-e29b-41d4-a716-446655440000",
                 "conversationId":"c-1","senderId":"u-1","content":"hi"}
                """;
        consumer.onMessage(payload);

        verify(messageService).handle(any());
        verify(kafka, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("AccessDeniedException → публикуется MessageRejectedEvent в REJECTED топик")
    void accessDeniedPublishesRejected() throws Exception {
        String payload = """
                {"messageId":"550e8400-e29b-41d4-a716-446655440000",
                 "conversationId":"c-1","senderId":"u-1","content":"hi"}
                """;
        doThrow(new AccessDeniedException("no access")).when(messageService).handle(any());

        consumer.onMessage(payload);

        verify(kafka).send(eq(AppConstants.ConversationTopics.REJECTED_MESSAGE_TOPIC), eq("u-1"), contains("no access"));
    }

    @Test
    @DisplayName("Ошибка при публикации rejected не пробрасывается")
    void rejectedPublishFailureSwallowed() throws Exception {
        String payload = """
                {"messageId":"550e8400-e29b-41d4-a716-446655440000",
                 "conversationId":"c-1","senderId":"u-1","content":"hi"}
                """;
        doThrow(new AccessDeniedException("no access")).when(messageService).handle(any());
        when(kafka.send(anyString(), anyString(), anyString())).thenThrow(new RuntimeException("kafka down"));

        // не должно бросить
        consumer.onMessage(payload);
    }
}