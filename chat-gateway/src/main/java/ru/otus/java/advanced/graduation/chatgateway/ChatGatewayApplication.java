package ru.otus.java.advanced.graduation.chatgateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import ru.otus.java.advanced.graduation.chatcommon.config.TextConfig;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtProperties;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

/**
 * Главная точка входа для приложения Chat Gateway.
 * <p>
 * Это Spring Boot-приложение служит WebSocket-шлюзом для распределенной платформы чатов.
 * Оно обрабатывает WebSocket-соединения, аутентифицирует пользователей через JWT-токены
 * и маршрутизирует сообщения между клиентами и бэкенд-сервисами через Kafka.
 * </p>
 * <p>
 * Приложение импортирует общие классы конфигурации для работы с JWT и текстовыми шаблонами
 * из модуля chat-common.
 * </p>
 */
@SpringBootApplication
@Import({JwtUtil.class, JwtProperties.class, TextConfig.class})
public class ChatGatewayApplication {

    /**
     * Точка входа приложения.
     *
     * @param args аргументы командной строки, переданные приложению
     */
    public static void main(String[] args) {
        SpringApplication.run(ChatGatewayApplication.class, args);
    }

}
