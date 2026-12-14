package ru.otus.java.advanced.graduation.chatgateway.handler;

import lombok.AccessLevel;
import lombok.NonNull;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Mono;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.WsSendCommand;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatgateway.session.Connection;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionRegistry;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;


/**
 * WebSocket-обработчик для чат-соединений.
 * <p>
 * Этот компонент обрабатывает полный жизненный цикл WebSocket-соединения для чат-шлюза:
 * </p>
 * <ul>
 *   <li>Аутентифицирует пользователей через JWT-токен, извлеченный из параметров запроса при подключении</li>
 *   <li>Регистрирует сессию в {@link SessionRegistry} для доставки сообщений</li>
 *   <li>Обрабатывает входящие сообщения от клиентов и перенаправляет их в Kafka</li>
 *   <li>Доставляет исходящие сообщения из Kafka/Redis клиенту через WebSocket</li>
 *   <li>Обеспечивает корректную очистку при разрыве соединения или ошибке</li>
 * </ul>
 * <p>
 * Обработчик реализует {@link WebSocketHandler} для интеграции с реактивной поддержкой
 * WebSocket в Spring WebFlux.
 * </p>
 */
@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatWebSocketHandler implements WebSocketHandler {

    JwtUtil jwtUtil;
    SessionRegistry registry;
    KafkaTemplate<String, String> kafka;
    TextTemplate textTemplate;
    String gatewayInstanceId;

    /**
     * Создает новый ChatWebSocketHandler с необходимыми зависимостями.
     *
     * @param jwtUtil             утилита для валидации JWT-токена и извлечения ID пользователя
     * @param registry            реестр сессий для управления WebSocket-соединениями
     * @param kafka               Kafka-шаблон для публикации сообщений в топики
     * @param textTemplate        утилита шаблонов для локализованных лог-сообщений
     * @param gatewayInstanceId   уникальный идентификатор данного экземпляра шлюза
     */
    public ChatWebSocketHandler(JwtUtil jwtUtil, SessionRegistry registry,
                                KafkaTemplate<String, String> kafka,
                                TextTemplate textTemplate,
                                @Qualifier("gatewayInstanceId") String gatewayInstanceId) {
        this.jwtUtil = jwtUtil;
        this.registry = registry;
        this.kafka = kafka;
        this.textTemplate = textTemplate;
        this.gatewayInstanceId = gatewayInstanceId;
    }

    /**
     * Обрабатывает новое WebSocket-соединение.
     * <p>
     * Этот метод вызывается Spring WebFlux при установлении клиентом WebSocket-соединения.
     * Он выполняет следующие шаги:
     * </p>
     * <ol>
     *   <li>Извлекает и валидирует ID пользователя из JWT-токена в параметрах запроса</li>
     *   <li>Регистрирует соединение в реестре сессий</li>
     *   <li>Настраивает обработку входящих сообщений (прием -> парсинг -> отправка в Kafka)</li>
     *   <li>Настраивает доставку исходящих сообщений (из sink реестра -> WebSocket send)</li>
     *   <li>Обеспечивает корректную очистку при завершении соединения</li>
     * </ol>
     *
     * @param session WebSocket-сессия, представляющая клиентское соединение
     * @return {@link Mono}, который завершается при закрытии соединения
     */
    @Override
    public Mono<Void> handle(@NonNull WebSocketSession session) {
        String userId;
        try {
            userId = extractUserIdFromSession(session);
        } catch (Exception e) {
            log.warn(textTemplate.getClassifiedText(
                    getClass(), "token.invalid-or-empty", TextTemplate.LogType.WARN,
                    e.getMessage()));
            return session.close();
        }

        return Mono.defer(() -> {
            Connection connection = registry.register(userId, session);
            log.info(textTemplate.getClassifiedText(
                    getClass(), "ws.connection", TextTemplate.LogType.INFO,
                    userId, gatewayInstanceId));

            Mono<Void> inbound = session.receive()
                    .map(WebSocketMessage::getPayloadAsText)
                    .concatMap(raw -> forward(userId, raw)
                            .onErrorResume(e -> {
                                log.error(
                                        textTemplate.getClassifiedText(
                                                getClass(), "kafka.publish.user.failed",
                                                TextTemplate.LogType.ERROR,
                                                userId, e.getMessage()));
                                return Mono.empty();
                            }))
                    .then();

            Mono<Void> outbound = session.send(
                    connection.outbound().asFlux().map(session::textMessage));

            return Mono.when(inbound, outbound)
                    .doFinally(signal -> {
                        registry.remove(userId, connection);
                        log.info(
                                textTemplate.getClassifiedText(
                                        getClass(), "ws.disconnected",
                                        TextTemplate.LogType.INFO,
                                        userId, signal));
                    });
        });
    }

    /**
     * Перенаправляет входящее сообщение от клиента в Kafka.
     * <p>
     * Парсит сырой JSON-полезную нагрузку как {@link WsSendCommand}, формирует
     * {@link IncomingMessageDto} с аутентифицированным пользователем как отправителем
     * и публикует его в Kafka-топик {@code NEW_MESSAGE_TOPIC}.
     * </p>
     *
     * @param userId ID аутентифицированного пользователя (отправитель сообщения)
     * @param raw    сырой JSON-полезная нагрузка, полученная от WebSocket-клиента
     * @return {@link Mono}, который завершается при успешной отправке сообщения в Kafka,
     *         или завершается пустым при ошибках парсинга/публикации (ошибки логируются)
     */
    private Mono<?> forward(String userId, String raw) {
        log.info(textTemplate.getClassifiedText(getClass(), "ws.received",
                TextTemplate.LogType.INFO,
                userId, raw));
        try {
            WsSendCommand cmd = JsonUtil.MAPPER.readValue(raw, WsSendCommand.class);
            IncomingMessageDto dto = IncomingMessageDto.builder()
                    .messageId(cmd.messageId())
                    .conversationId(cmd.conversationId())
                    .senderId(userId)
                    .content(cmd.content())
                    .replyTo(cmd.replyToId())
                    .build();

            return Mono.fromFuture(kafka.send(AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC, userId,
                            JsonUtil.toJson(dto)))
                    .doOnSuccess(result -> log.info(
                            textTemplate.getClassifiedText(
                                    getClass(), "kafka.sent-to", TextTemplate.LogType.INFO,
                                    result.getRecordMetadata())))
                    .doOnError(e -> log.error(textTemplate.getClassifiedText(
                            getClass(), "kafka.failed.receive", TextTemplate.LogType.ERROR,
                            e.getMessage())));
        } catch (JsonProcessingException e) {
            log.error(textTemplate.getClassifiedText(
                    getClass(), "ws.json.parsing.failure", TextTemplate.LogType.ERROR,
                    userId, raw, e.getMessage()));
            return Mono.empty();
        }
    }

    /**
     * Извлекает ID пользователя из параметров запроса WebSocket-сессии.
     * <p>
     * Ожидает параметр запроса {@code token}, содержащий валидный JWT. Токен
     * URL-декодируется и валидируется с помощью {@link JwtUtil} для извлечения ID пользователя.
     * </p>
     *
     * @param session WebSocket-сессия, содержащая информацию о рукопожатии
     * @return ID пользователя, извлеченный из JWT-токена
     * @throws IllegalArgumentException если параметр token отсутствует в строке запроса
     * @throws RuntimeException         если токен не может быть распарсен или декодирован
     */
    private String extractUserIdFromSession(WebSocketSession session) {
        String query = session.getHandshakeInfo().getUri().getQuery();
        String token = Arrays.stream(Optional.ofNullable(query).orElse("").split("&"))
                .filter(p -> p.startsWith("token="))
                .findFirst()
                .map(p -> {
                    try {
                        return URLDecoder.decode(p.substring(6), StandardCharsets.UTF_8);
                    } catch (Exception e) {
                        throw new RuntimeException(textTemplate.format("exception.token.parse.failure",
                                e));
                    }
                })
                .orElseThrow(() -> new IllegalArgumentException(
                        textTemplate.format("exception.token.required")));
        return jwtUtil.extractUserId(token);
    }
}