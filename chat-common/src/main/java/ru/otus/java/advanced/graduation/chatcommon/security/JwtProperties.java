package ru.otus.java.advanced.graduation.chatcommon.security;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Настройки подписи и времени жизни JWT.
 *
 * <p>Префикс {@code chat.security.jwt}. Секрет обязателен и не имеет значения
 * по умолчанию: при его отсутствии контекст не поднимется, что исключает
 * незаметный старт с общеизвестным ключом.</p>
 *
 * <p>Секрет должен быть идентичен в {@code chat-api} (выпуск токенов)
 * и {@code chat-gateway} (проверка), иначе шлюз отвергнет все токены.</p>
 */

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "chat.security.jwt")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class JwtProperties {

    /**
     * Ключ HMAC-SHA. Минимум 32 байта для HS256. Задаётся только из secrets.
     */
    String secret;

    /**
     * Время жизни токена в миллисекундах. По умолчанию 24 часа.
     */
    long expirationInMs = 86_400_000L;

}
