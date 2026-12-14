package ru.otus.java.advanced.graduation.chatgateway.session;

import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Sinks;

/**
 * Неизменяемая запись, представляющая WebSocket-соединение с его sink для исходящих сообщений.
 * <p>
 * Эта запись инкапсулирует WebSocket-сессию и реактивный sink для отправки
 * сообщений подключенному клиенту. Sink использует multicast-процессор с
 * буферизацией обратного давления для обработки множественных подписчиков и медленных потребителей.
 * </p>
 *
 * @param session  WebSocket-сессия для клиентского соединения
 * @param outbound реактивный sink для эмиссии исходящих сообщений клиенту
 */
public record Connection(WebSocketSession session, Sinks.Many<String> outbound) {}