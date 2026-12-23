package ru.otus.java.advanced.graduation.chatgateway.kafka;

import org.junit.jupiter.api.*;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OutboundMessageConsumerTest {

    private SessionRegistry registry;
    private ReactiveRedisTemplate<String, String> redis;
    private ReactiveValueOperations<String, String> ops;
    private OutboundMessageConsumer consumer;

    private final java.util.Map<String, String> store = new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        registry = mock(SessionRegistry.class);
        redis = mock(ReactiveRedisTemplate.class);
        ops = mock(ReactiveValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenAnswer(inv -> Mono.just(
                        store.putIfAbsent(inv.getArgument(0), inv.getArgument(1)) == null));
        consumer = new OutboundMessageConsumer(registry, redis);
    }

    @Test
    @DisplayName("Ключ дедупликации включает и messageId, и userId")
    void dedupKeyIsPerMessageAndUser() throws Exception {
        when(registry.hasLocalSession(anyString())).thenReturn(true);

        consumer.onEvent(payload("m-1", "[\"u-1\",\"u-2\"]"));
        consumer.onEvent(payload("m-1", "[\"u-1\",\"u-2\"]"));   // повтор того же сообщения
        consumer.onEvent(payload("m-2", "[\"u-1\"]"));           // другое сообщение

        verify(registry, times(1)).deliver(eq("u-1"), contains("m-1"));
        verify(registry, times(1)).deliver(eq("u-2"), contains("m-1"));
        verify(registry, times(1)).deliver(eq("u-1"), contains("m-2"));

        assertThat(store).containsOnlyKeys("delivered:m-1:u-1", "delivered:m-1:u-2", "delivered:m-2:u-1");
    }

    private String payload(String messageId, String recipients) {
        return """
                {"message":{"id":"%s","conversationId":"c-1","senderId":"u-0",
                 "content":"hi","type":"TEXT","createdAt":[2026,11,28,17,0]},
                 "recipientIds":%s}
                """.formatted(messageId, recipients);
    }

    @Test
    @DisplayName("Первая доставка проходит, повторная отсекается Redis-ключом")
    void deduplicates() throws Exception {
        when(registry.hasLocalSession("u-1")).thenReturn(true);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class)))
                .thenReturn(Mono.just(true), Mono.just(false));

        consumer.onEvent(payload("m-1", "[\"u-1\"]"));
        consumer.onEvent(payload("m-1", "[\"u-1\"]"));

        verify(registry, times(1)).deliver(eq("u-1"), anyString());
    }

    @Test
    void skipsUsersWithoutLocalSession() throws Exception {
        when(registry.hasLocalSession("u-2")).thenReturn(false);

        consumer.onEvent(payload("m-1", "[\"u-2\"]"));

        verify(registry, never()).deliver(anyString(), anyString());
        verifyNoInteractions(ops);
    }
}