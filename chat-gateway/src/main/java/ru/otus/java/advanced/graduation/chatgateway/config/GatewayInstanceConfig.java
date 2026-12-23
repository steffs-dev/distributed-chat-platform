package ru.otus.java.advanced.graduation.chatgateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * Конфигурация для генерации или предоставления уникального идентификатора экземпляра шлюза.
 * <p>
 * Эта конфигурация предоставляет бин {@code gatewayInstanceId}, который уникально идентифицирует
 * данный экземпляр шлюза в кластерном развертывании. ID используется для:
 * </p>
 * <ul>
 *   <li>ID групп потребителей Kafka, чтобы каждый экземпляр шлюза обрабатывал сообщения независимо для своих локальных сессий</li>
 *   <li>Логирования и мониторинга для различия между экземплярами шлюза</li>
 *   <li>Привязки сессий и решений о маршрутизации</li>
 * </ul>
 * <p>
 * ID можно настроить через свойство {@code gateway.instance-id}.
 * Если не указан, при запуске генерируется случайный UUID.
 * </p>
 *
 * @since 1.0
 */
@Configuration
public class GatewayInstanceConfig {

    /**
     * Предоставляет уникальный идентификатор для данного экземпляра шлюза.
     *
     * @param configured значение свойства {@code gateway.instance-id}, или пустая строка, если не задано
     * @return настроенный ID экземпляра или случайно сгенерированный UUID, если не настроен
     */
    @Bean("gatewayInstanceId")
    public String gatewayInstanceId(
            @Value("${gateway.instance-id:}") String configured) {
        return configured.isBlank() ? UUID.randomUUID().toString() : configured;
    }
}
