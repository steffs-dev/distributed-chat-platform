package ru.otus.java.advanced.graduation.chatgateway.handler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.web.reactive.socket.HandshakeInfo;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.Connection;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import java.net.URI;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatWebSocketHandlerTest {

    @Mock JwtUtil jwtUtil;
    @Mock SessionRegistry registry;
    @Mock KafkaTemplate<String, String> kafka;
    @Mock TextTemplate textTemplate;
    @Mock WebSocketSession session;
    @Mock HandshakeInfo handshakeInfo;
    @Mock SendResult<String, String> sendResult;
    @Mock org.apache.kafka.clients.producer.RecordMetadata recordMetadata;

    ChatWebSocketHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ChatWebSocketHandler(
                jwtUtil, registry, kafka, textTemplate, "gw-test-1");
    }

    private void stubHandshake(String uri) {
        when(session.getHandshakeInfo()).thenReturn(handshakeInfo);
        when(handshakeInfo.getUri()).thenReturn(URI.create(uri));
    }

    private Connection stubRegistration(String userId) {
        Connection conn = new Connection(session,
                Sinks.many().multicast().onBackpressureBuffer(1024, false));
        when(registry.register(userId, session)).thenReturn(conn);
        when(session.receive()).thenReturn(Flux.empty());
        when(session.send(any())).thenReturn(Mono.empty());
        return conn;
    }

    @Test
    @DisplayName("Невалидный JWT закрывает сессию без регистрации")
    void closesOnInvalidToken() {
        stubHandshake("ws://localhost/ws/chat?token=bad");
        when(jwtUtil.extractUserId("bad")).thenThrow(new UnauthorizedException("bad"));
        when(session.close()).thenReturn(Mono.empty());

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(session).close();
        verifyNoInteractions(registry);
    }

    @Test
    @DisplayName("Без параметра token закрывает сессию")
    void closesOnMissingToken() {
        stubHandshake("ws://localhost/ws/chat?foo=bar");
        when(session.close()).thenReturn(Mono.empty());

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(session).close();
        verifyNoInteractions(registry);
    }

    @Test
    @DisplayName("Без query string закрывает сессию")
    void closesOnNoQuery() {
        stubHandshake("ws://localhost/ws/chat");
        when(session.close()).thenReturn(Mono.empty());

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(session).close();
        verifyNoInteractions(registry);
    }

    @Test
    @DisplayName("Некорректный URL-encoded токен закрывает сессию")
    void closesOnBrokenUrlEncoding() {
        java.net.URI mockUri = mock(java.net.URI.class);
        when(mockUri.getQuery()).thenReturn("token=%ZZ");
        when(session.getHandshakeInfo()).thenReturn(handshakeInfo);
        when(handshakeInfo.getUri()).thenReturn(mockUri);
        when(session.close()).thenReturn(Mono.empty());

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(session).close();
        verifyNoInteractions(registry);
    }

    @Test
    @DisplayName("Валидный токен регистрирует сессию и снимает её при закрытии")
    void registersAndRemoves() {
        stubHandshake("ws://localhost/ws/chat?token=jwt");
        when(jwtUtil.extractUserId("jwt")).thenReturn("u-1");
        Connection conn = stubRegistration("u-1");

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(registry).register("u-1", session);
        verify(registry).remove("u-1", conn);
    }

    @Test
    @DisplayName("Токен с URL-encoding корректно декодируется")
    void decodesUrlEncodedToken() {
        stubHandshake("ws://localhost/ws/chat?token=a%20b");
        when(jwtUtil.extractUserId("a b")).thenReturn("u-1");
        stubRegistration("u-1");

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(jwtUtil).extractUserId("a b");
    }

    @Test
    @DisplayName("Сообщение клиента отправляется в Kafka с senderId из токена")
    void forwardsMessageToKafka() throws Exception {
        stubHandshake("ws://localhost/ws/chat?token=jwt");
        when(jwtUtil.extractUserId("jwt")).thenReturn("u-1");
        stubRegistration("u-1");

        WebSocketMessage msg = mock(WebSocketMessage.class);
        when(msg.getPayloadAsText()).thenReturn(
                "{\"messageId\":\"m-1\",\"conversationId\":\"c-1\",\"content\":\"hi\"}");
        when(session.receive()).thenReturn(Flux.just(msg));

        when(sendResult.getRecordMetadata()).thenReturn(recordMetadata);
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        StepVerifier.create(handler.handle(session)).verifyComplete();

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(
                eq(AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC),
                eq("u-1"),
                payload.capture());

        IncomingMessageDto dto = JsonUtil.MAPPER.readValue(payload.getValue(), IncomingMessageDto.class);
        assertThat(dto.messageId()).isEqualTo("m-1");
        assertThat(dto.conversationId()).isEqualTo("c-1");
        assertThat(dto.senderId()).isEqualTo("u-1");
        assertThat(dto.content()).isEqualTo("hi");
        assertThat(dto.replyTo()).isNull();
    }

    @Test
    @DisplayName("Битый JSON от клиента не отправляется в Kafka и не рвёт соединение")
    void brokenJsonSkipsKafka() {
        stubHandshake("ws://localhost/ws/chat?token=jwt");
        when(jwtUtil.extractUserId("jwt")).thenReturn("u-1");
        stubRegistration("u-1");

        WebSocketMessage msg = mock(WebSocketMessage.class);
        when(msg.getPayloadAsText()).thenReturn("not-json");
        when(session.receive()).thenReturn(Flux.just(msg));

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(kafka, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Ошибка kafka.send не рвёт поток — onErrorResume возвращает пустоту")
    void kafkaFailureDoesNotBreakStream() {
        stubHandshake("ws://localhost/ws/chat?token=jwt");
        when(jwtUtil.extractUserId("jwt")).thenReturn("u-1");
        stubRegistration("u-1");

        WebSocketMessage msg = mock(WebSocketMessage.class);
        when(msg.getPayloadAsText()).thenReturn(
                "{\"messageId\":\"m-1\",\"conversationId\":\"c-1\",\"content\":\"hi\"}");
        when(session.receive()).thenReturn(Flux.just(msg));

        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("kafka down")));

        StepVerifier.create(handler.handle(session)).verifyComplete();

        verify(kafka).send(anyString(), anyString(), anyString());
        verify(registry).remove(eq("u-1"), any(Connection.class));
    }
}