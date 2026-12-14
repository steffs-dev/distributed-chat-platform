package ru.otus.java.advanced.graduation.chatgateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import ru.otus.java.advanced.graduation.chatgateway.session.SessionTerminateListener;

/**
 * Конфигурация для реактивного контейнера слушателей сообщений Redis.
 * <p>
 * Предоставляет бин {@link ReactiveRedisMessageListenerContainer}, который позволяет
 * реактивно подписываться на Redis-каналы для получения команд завершения сессий
 * и других меж-шлюзовых коммуникаций.
 * </p>
 */
@Configuration
public class RedisListenerConfig {

    /**
     * Создает реактивный контейнер слушателей сообщений Redis.
     * <p>
     * Контейнер используется {@link SessionTerminateListener}
     * для подписки на события завершения сессий, публикуемые через Redis.
     * </p>
     *
     * @param connectionFactory реактивная фабрика соединений Redis
     * @return настроенный {@link ReactiveRedisMessageListenerContainer}
     */
    @Bean
    public ReactiveRedisMessageListenerContainer reactiveRedisMessageListenerContainer(
            ReactiveRedisConnectionFactory connectionFactory) {
        return new ReactiveRedisMessageListenerContainer(connectionFactory);
    }
}
