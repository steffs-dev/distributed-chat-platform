package ru.otus.java.advanced.graduation.chatgateway.session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.context.support.ResourceBundleMessageSource;
import reactor.core.publisher.Flux;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SessionTerminateListenerTest {

    @Mock SessionRegistry sessionRegistry;
    @Mock ReactiveRedisMessageListenerContainer container;

    SessionTerminateListener listener;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        listener = new SessionTerminateListener(
                sessionRegistry, container, new TextTemplate(ms));
    }

    @Test
    @DisplayName("Сообщение из Redis триггерит terminate у реестра")
    void terminatesUserFromRedisMessage() {
        ReactiveSubscription.Message msg = mock(ReactiveSubscription.Message.class);
        when(msg.getMessage()).thenReturn(
                "{\"userId\":\"u-1\",\"reason\":\"ban\",\"type\":\"BAN\"}");

        when(container.receive(any(ChannelTopic.class))).thenReturn(Flux.just(msg));

        listener.subscribe();

        verify(sessionRegistry).terminate("u-1", "ban");
    }

    @Test
    @DisplayName("Битый JSON не роняет подписку")
    void handlesBrokenJson() {
        ReactiveSubscription.Message msg = mock(ReactiveSubscription.Message.class);
        when(msg.getMessage()).thenReturn("not-json");

        when(container.receive(any(ChannelTopic.class))).thenReturn(Flux.just(msg));

        listener.subscribe();

        verify(sessionRegistry, never()).terminate(anyString(), anyString());
    }

    @Test
    @DisplayName("Пустой поток из Redis не падает")
    void handlesEmptyStream() {
        when(container.receive(any(ChannelTopic.class))).thenReturn(Flux.empty());

        listener.subscribe();

        verifyNoInteractions(sessionRegistry);
    }
}