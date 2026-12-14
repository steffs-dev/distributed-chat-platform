package ru.otus.java.advanced.graduation.chatgateway.config;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.handler.SimpleUrlHandlerMapping;
import org.springframework.web.reactive.socket.server.support.WebSocketHandlerAdapter;
import ru.otus.java.advanced.graduation.chatgateway.handler.ChatWebSocketHandler;

import java.util.Map;

/**
 * Конфигурация для маппинга WebSocket-эндпоинтов.
 * <p>
 * Эта конфигурация настраивает маппинг обработчика WebSocket для чат-эндпоинта
 * {@code /ws/chat} и предоставляет бин {@link WebSocketHandlerAdapter}, необходимый
 * для реактивной обработки WebSocket.
 * </p>
 */
@Configuration
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class WebSocketConfig {

    ChatWebSocketHandler chatWebSocketHandler;

    /**
     * Создает и настраивает маппинг WebSocket-обработчика.
     * <p>
     * Маппит эндпоинт {@code /ws/chat} на {@link ChatWebSocketHandler}
     * с высоким приоритетом (order -1), чтобы обеспечить приоритет над другими маппингами.
     * </p>
     *
     * @return настроенный {@link HandlerMapping} для WebSocket-соединений
     */
    @Bean
    public HandlerMapping webSocketHandlerMapping() {
        SimpleUrlHandlerMapping handlerMapping = new SimpleUrlHandlerMapping();
        handlerMapping.setUrlMap(Map.of("/ws/chat", chatWebSocketHandler));
        handlerMapping.setOrder(-1);
        return handlerMapping;
    }

    /**
     * Предоставляет бин адаптера WebSocket-обработчика.
     * <p>
     * Адаптер необходим Spring WebFlux для обработки реактивных WebSocket-соединений.
     * </p>
     *
     * @return новый экземпляр {@link WebSocketHandlerAdapter}
     */
    @Bean
    public WebSocketHandlerAdapter handlerAdapter() {
        return new WebSocketHandlerAdapter();
    }
}
