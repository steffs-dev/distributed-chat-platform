package ru.otus.java.advanced.graduation.chatgateway.session;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SessionRegistryTest {

    private SessionRegistry registry;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        registry = new SessionRegistry(new TextTemplate(ms));
    }

    private WebSocketSession session() {
        WebSocketSession s = mock(WebSocketSession.class);
        when(s.close(any())).thenReturn(Mono.empty());
        return s;
    }

    // ============================================================
    // register
    // ============================================================

    @Test
    @DisplayName("register сохраняет сессию в реестре и делает её видимой через hasLocalSession")
    void registerAndLookup() {
        registry.register("u-1", session());

        assertThat(registry.hasLocalSession("u-1")).isTrue();
        assertThat(registry.hasLocalSession("u-2")).isFalse();
    }

    @Test
    @DisplayName("register возвращает Connection с той же сессией и рабочим sink")
    void registerReturnsConnection() {
        WebSocketSession s = session();

        Connection conn = registry.register("u-1", s);

        assertThat(conn).isNotNull();
        assertThat(conn.session()).isSameAs(s);
        assertThat(conn.outbound()).isNotNull();
    }

    @Test
    @DisplayName("Повторный register вытесняет старую сессию и завершает её sink")
    void registerReplacesPreviousAndCompletesIt() {
        Connection first = registry.register("u-1", session());

        // Подписываемся ДО второй регистрации — иначе multicast-sink не отдаст onComplete
        StepVerifier firstVerifier = StepVerifier.create(first.outbound().asFlux())
                .expectComplete()
                .verifyLater();

        Connection second = registry.register("u-1", session());

        firstVerifier.verify(Duration.ofSeconds(1));
        assertThat(second).isNotSameAs(first);
        assertThat(registry.hasLocalSession("u-1")).isTrue();
    }

    @Test
    @DisplayName("Каждый register создаёт независимый sink")
    void eachRegisterCreatesNewSink() {
        Connection c1 = registry.register("u-1", session());
        Connection c2 = registry.register("u-1", session());

        assertThat(c1.outbound()).isNotSameAs(c2.outbound());
    }

    @Test
    @DisplayName("deliver не падает для неизвестного пользователя")
    void deliverToUnknownUserIsNoop() {
        assertThatCode(() -> registry.deliver("ghost", "{}"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("deliver отправляет сообщение в sink зарегистрированного пользователя")
    void deliverToRegisteredUser() {
        Connection conn = registry.register("u-1", session());

        StepVerifier.create(conn.outbound().asFlux())
                .then(() -> registry.deliver("u-1", "{\"type\":\"PING\"}"))
                .expectNext("{\"type\":\"PING\"}")
                .thenCancel()
                .verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("deliver доставляет несколько сообщений в исходном порядке")
    void deliverPreservesOrder() {
        Connection conn = registry.register("u-1", session());

        StepVerifier.create(conn.outbound().asFlux())
                .then(() -> {
                    registry.deliver("u-1", "first");
                    registry.deliver("u-1", "second");
                    registry.deliver("u-1", "third");
                })
                .expectNext("first", "second", "third")
                .thenCancel()
                .verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("После реконнекта deliver уходит в новую сессию, старая отброшена")
    void deliverAfterReconnectGoesToNewSession() {
        registry.register("u-1", session());
        Connection fresh = registry.register("u-1", session());

        StepVerifier.create(fresh.outbound().asFlux())
                .then(() -> registry.deliver("u-1", "after-reconnect"))
                .expectNext("after-reconnect")
                .thenCancel()
                .verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("deliver при FAIL_OVERFLOW закрывает сессию с POLICY_VIOLATION")
    void deliverOnOverflowClosesSession() throws Exception {
        WebSocketSession s = session();
        Sinks.Many<String> failingSink = mock(Sinks.Many.class);
        doThrow(new Sinks.EmissionException(Sinks.EmitResult.FAIL_OVERFLOW, "overflow"))
                .when(failingSink).emitNext(anyString(), any());

        injectConnection("u-1", new Connection(s, failingSink));

        registry.deliver("u-1", "msg");

        // CloseStatus.POLICY_VIOLATION = 1008
        verify(s).close(argThat(cs ->
                cs.getCode() == CloseStatus.POLICY_VIOLATION.getCode()));
    }

    @Test
    @DisplayName("deliver при прочих EmissionException только логирует WARN, сессию не закрывает")
    void deliverOnOtherEmissionErrorLogsWarnWithoutClosingSession() throws Exception {
        WebSocketSession s = session();
        Sinks.Many<String> failingSink = mock(Sinks.Many.class);
        doThrow(new Sinks.EmissionException(Sinks.EmitResult.FAIL_ZERO_SUBSCRIBER, "no subscribers"))
                .when(failingSink).emitNext(anyString(), any());

        injectConnection("u-1", new Connection(s, failingSink));

        // Перехватываем логи SessionRegistry
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        Logger logger = (Logger) LoggerFactory.getLogger(SessionRegistry.class);
        logger.addAppender(appender);
        try {
            registry.deliver("u-1", "msg");

            // сессия НЕ закрывается
            verify(s, never()).close(any(CloseStatus.class));

            // и в лог уходит WARN
            assertThat(appender.list)
                    .anyMatch(e -> e.getLevel() == Level.WARN);
        } finally {
            logger.detachAppender(appender);
        }
    }

    /**
     * Кладёт Connection в byUser в обход register() — чтобы подменить sink на мок.
     * byUser — private final Map, поэтому пишем через reflection.
     */
    @SuppressWarnings("unchecked")
    private void injectConnection(String userId, Connection conn) throws Exception {
        Field field = SessionRegistry.class.getDeclaredField("byUser");
        field.setAccessible(true);
        Map<String, Connection> map = (Map<String, Connection>) field.get(registry);
        map.put(userId, conn);
    }

    @Test
    @DisplayName("terminate неизвестного пользователя не падает")
    void terminateUnknownUserIsNoop() {
        assertThatCode(() -> registry.terminate("ghost", "kicked")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("terminate отправляет SESSION_TERMINATED в sink")
    void terminateSendsNotification() {
        Connection conn = registry.register("u-1", session());

        StepVerifier.create(conn.outbound().asFlux())
                .then(() -> registry.terminate("u-1", "ban"))
                .expectNextMatches(msg -> msg.contains("SESSION_TERMINATED")
                        && msg.contains("\"reason\":\"ban\""))
                .thenCancel()
                .verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("terminate закрывает WebSocket-сессию с POLICY_VIOLATION")
    void terminateClosesSession() {
        WebSocketSession s = session();
        registry.register("u-1", s);

        registry.terminate("u-1", "kick");

        await().atMost(Duration.ofSeconds(2))
                .untilAsserted(() ->
                        verify(s).close(eq(CloseStatus.POLICY_VIOLATION)));
    }

    @Test
    @DisplayName("terminate убирает пользователя из реестра после задержки")
    void terminateRemovesUserFromRegistry() {
        registry.register("u-1", session());

        registry.terminate("u-1", "ban");

        await().atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> assertThat(registry.hasLocalSession("u-1")).isFalse());
    }

    @Test
    @DisplayName("terminate экранирует двойные кавычки в reason")
    void terminateEscapesQuotesInReason() {
        Connection conn = registry.register("u-1", session());

        StepVerifier.create(conn.outbound().asFlux())
                .then(() -> registry.terminate("u-1", "reason with \"quotes\""))
                .expectNextMatches(msg -> msg.contains("\\\"quotes\\\""))
                .thenCancel()
                .verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("Повторный terminate после завершения не падает")
    void terminateTwiceIsNoop() {
        registry.register("u-1", session());
        registry.terminate("u-1", "ban");

        await().atMost(Duration.ofSeconds(2))
                .untilAsserted(() -> assertThat(registry.hasLocalSession("u-1")).isFalse());

        assertThatCode(() -> registry.terminate("u-1", "ban")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("remove удаляет только совпадающий Connection — защита от гонки реконнекта")
    void removeIsConditional() {
        Connection old = registry.register("u-1", session());
        Connection fresh = registry.register("u-1", session());

        registry.remove("u-1", old);

        assertThat(registry.hasLocalSession("u-1")).isTrue();
        registry.remove("u-1", fresh);
        assertThat(registry.hasLocalSession("u-1")).isFalse();
    }

    @Test
    @DisplayName("remove завершает sink удалённого Connection")
    void removeCompletesSink() {
        Connection conn = registry.register("u-1", session());

        StepVerifier verifier = StepVerifier.create(conn.outbound().asFlux())
                .expectComplete()
                .verifyLater();

        registry.remove("u-1", conn);

        verifier.verify(Duration.ofSeconds(1));
    }

    @Test
    @DisplayName("remove чужого Connection не вытесняет текущий")
    void removeForeignConnectionIsNoop() {
        Connection current = registry.register("u-1", session());
        Connection foreign = new Connection(
                mock(WebSocketSession.class),
                Sinks.many().multicast().onBackpressureBuffer(16, false));

        registry.remove("u-1", foreign);

        assertThat(registry.hasLocalSession("u-1")).isTrue();
        // текущий Connection не тронут — его sink ещё можно использовать
        assertThat(current.outbound()).isNotNull();
    }
}