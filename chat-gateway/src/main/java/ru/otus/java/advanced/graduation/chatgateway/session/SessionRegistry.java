package ru.otus.java.advanced.graduation.chatgateway.session;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.CloseStatus;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Реестр для управления активными WebSocket-сессиями по пользователям.
 * <p>
 * Этот компонент поддерживает потокобезопасное отображение ID пользователей в их активные
 * объекты {@link Connection}. Он предоставляет методы для регистрации новых соединений,
 * доставки сообщений подключенным пользователям, завершения сессий и очистки
 * отключенных сессий.
 * </p>
 * <p>
 * Реестр гарантирует, что каждый пользователь может иметь не более одного активного соединения
 * на данном экземпляре шлюза. При регистрации нового соединения для пользователя,
 * у которого уже есть активное соединение, предыдущее соединение корректно завершается.
 * </p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SessionRegistry {

    TextTemplate textTemplate;

    Map<String, Connection> byUser = new ConcurrentHashMap<>();

    /**
     * Регистрирует новое WebSocket-соединение для пользователя.
     * <p>
     * Создает новый {@link Connection} с реактивным sink для доставки исходящих сообщений.
     * Если у пользователя уже есть активное соединение, исходящий sink предыдущего
     * соединения завершается (инициируя очистку) перед сохранением нового соединения.
     * </p>
     *
     * @param userId  уникальный идентификатор пользователя
     * @param session WebSocket-сессия для регистрации
     * @return новый созданный объект {@link Connection}
     */
    public Connection register(String userId, WebSocketSession session) {
        Sinks.Many<String> sink = Sinks.many()
                .multicast()
                .onBackpressureBuffer(1024, false);

        Connection connection = new Connection(session, sink);
        Connection previous = byUser.put(userId, connection);
        if (previous != null) {
            previous.outbound().tryEmitComplete();
        }
        return connection;
    }

    /**
     * Доставляет сообщение в WebSocket-соединение пользователя, если он подключен.
     * <p>
     * Пытается эмитить JSON-сообщение в исходящий sink пользователя. Использует
     * обработчик неудачной эмиссии с занятым ожиданием (busy-looping) с таймаутом 50 мс
     * для обработки обратного давления. Если sink переполнен, WebSocket-сессия
     * закрывается со статусом нарушения политики.
     * </p>
     *
     * @param userId уникальный идентификатор пользователя-получателя сообщения
     * @param json   JSON-сообщение для доставки
     */
    public void deliver(String userId, String json) {
        Connection connection = byUser.get(userId);
        if (connection == null) return;
        try {
            connection.outbound().emitNext(json,
                    Sinks.EmitFailureHandler.busyLooping(Duration.ofMillis(50)));
        } catch (Sinks.EmissionException e) {
            if (e.getReason() == Sinks.EmitResult.FAIL_OVERFLOW) {
                connection.session().close(CloseStatus.POLICY_VIOLATION).subscribe();
            } else {
                log.warn(textTemplate.getClassifiedText(getClass(),
                        "session.delivery.failed", TextTemplate.LogType.WARN,
                        userId, e.getReason()));
            }
        }
    }

    /**
     * Завершает сессию пользователя с указанной причиной.
     * <p>
     * Отправляет уведомление {@code SESSION_TERMINATED} в WebSocket-соединение пользователя,
     * кратковременно ждет (200 мс) для передачи сообщения, затем закрывает
     * соединение со статусом нарушения политики. Наконец, удаляет соединение из
     * реестра и завершает исходящий sink.
     * </p>
     *
     * @param userId уникальный идентификатор пользователя, чью сессию нужно завершить
     * @param reason причина завершения (будет включена в уведомление)
     */
    public void terminate(String userId, String reason) {
        Connection connection = byUser.get(userId);
        if (connection == null) {
            log.debug(textTemplate.getClassifiedText(
                    getClass(), "session.user.not-connected", TextTemplate.LogType.DEBUG,
                    userId));
            return;
        }

        log.info(textTemplate.getClassifiedText(
                getClass(), "session.connection.close", TextTemplate.LogType.INFO,
                userId, reason));

        String safeReason = reason.replace("\"", "\\\"");
        String notification = String.format(
                "{\"type\":\"SESSION_TERMINATED\",\"reason\":\"%s\"}", safeReason);
        connection.outbound().tryEmitNext(notification);

        Mono.delay(Duration.ofMillis(200))
                .flatMap(tick -> connection.session().close(CloseStatus.POLICY_VIOLATION))
                .doFinally(signal -> {
                    byUser.remove(userId, connection);
                    connection.outbound().tryEmitComplete();
                })
                .subscribe();
    }

    /**
     * Удаляет соединение из реестра, если оно совпадает с текущим зарегистрированным соединением.
     * <p>
     * Этот метод вызывается при нормальном закрытии WebSocket-соединения (не завершении
     * сервером). Он удаляет соединение только если оно все еще является текущим
     * зарегистрированным соединением для пользователя, предотвращая состояния гонки
     * с новыми соединениями.
     * </p>
     *
     * @param userId     уникальный идентификатор пользователя
     * @param connection соединение для удаления
     */
    public void remove(String userId, Connection connection) {
        if (byUser.remove(userId, connection)) {
            connection.outbound().tryEmitComplete();
        }
    }

    /**
     * Проверяет, есть ли у пользователя активная сессия на данном экземпляре шлюза.
     *
     * @param userId уникальный идентификатор пользователя
     * @return {@code true}, если у пользователя есть активная локальная сессия, {@code false} в противном случае
     */
    public boolean hasLocalSession(String userId) {
        return byUser.containsKey(userId);
    }
}