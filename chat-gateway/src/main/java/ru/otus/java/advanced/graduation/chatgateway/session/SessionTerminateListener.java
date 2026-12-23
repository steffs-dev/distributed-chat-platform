package ru.otus.java.advanced.graduation.chatgateway.session;

import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.event.SessionTermination;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

/**
 * Слушатель команд завершения сессий, получаемых через Redis.
 * <p>
 * Этот компонент подписывается на Redis-канал для команд завершения сессий
 * (обычно публикуемых сервисом аутентификации при отзыве или истечении токена пользователя).
 * При получении команды завершения он делегирует {@link SessionRegistry} для закрытия
 * WebSocket-соединения пользователя.
 * </p>
 * <p>
 * Слушатель автоматически переподписывается при ошибках подключения, используя
 * оператор {@code retry()} Reactor для обеспечения непрерывной доступности.
 * </p>
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SessionTerminateListener {

    SessionRegistry sessionRegistry;
    ReactiveRedisMessageListenerContainer container;
    TextTemplate textTemplate;

    /**
     * Инициализирует Redis-подписку на события завершения сессий.
     * <p>
     * Подписывается на канал {@code TERMINATE}, определенный в {@link AppConstants.SessionCommands}.
     * Обрабатывает входящие сообщения, десериализуя их в события {@link SessionTermination}
     * и делегируя реестру сессий для завершения соединения.
     * </p>
     * <p>
     * Ошибки при обработке сообщений логируются, но не останавливают подписку
     * благодаря операторам {@code onErrorResume} и {@code retry()}.
     * </p>
     */
    @PostConstruct
    public void subscribe() {
        container.receive(ChannelTopic.of(AppConstants.SessionCommands.TERMINATE))
                .flatMap(message -> handle(message.getMessage()))
                .doOnError(e -> log.error(textTemplate.getClassifiedText(
                        getClass(), "redis.listener.subscription.fail",
                        TextTemplate.LogType.ERROR,
                        e.getMessage())))
                .retry()
                .subscribe();

        log.info(textTemplate.getClassifiedText(
                getClass(), "redis.listener.subscription.success",
                TextTemplate.LogType.INFO,
                AppConstants.SessionCommands.TERMINATE));
    }

    /**
     * Обрабатывает отдельное сообщение завершения сессии из Redis.
     * <p>
     * Десериализует JSON-полезную нагрузку в событие {@link SessionTermination},
     * логирует запрос на завершение и делегирует реестру сессий
     * для завершения соединения пользователя.
     * </p>
     *
     * @param payload JSON-полезная нагрузка события завершения сессии
     * @return {@link Mono}, который завершается при обработке завершения
     */
    private Mono<Void> handle(String payload) {
        return Mono.fromCallable(() -> JsonUtil.MAPPER.readValue(payload, SessionTermination.class))
                .doOnNext(event -> {
                    log.info(textTemplate.getClassifiedText(
                            getClass(), "redis.listener.event-to-disconnect",
                            TextTemplate.LogType.INFO,
                            event.userId(), event.type()));
                    sessionRegistry.terminate(event.userId(), event.reason());
                })
                .onErrorResume(e -> {
                    log.error(textTemplate.getClassifiedText(
                            getClass(), "redis.listener.parse.fail", TextTemplate.LogType.ERROR,
                            payload, e.getMessage()));
                    return Mono.empty();
                })
                .then();
    }
}