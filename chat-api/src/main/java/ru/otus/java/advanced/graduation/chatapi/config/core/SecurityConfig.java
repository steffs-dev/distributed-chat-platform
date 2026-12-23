package ru.otus.java.advanced.graduation.chatapi.config.core;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Конфигурация безопасности: бины для хеширования паролей.
 */
@Configuration
@FieldDefaults(level = AccessLevel.PRIVATE)
public class SecurityConfig {

    /**
     * Создаёт BCrypt-энкодер паролей со стандартной силой (10 раундов).
     *
     * @return {@link PasswordEncoder} на базе BCrypt
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
