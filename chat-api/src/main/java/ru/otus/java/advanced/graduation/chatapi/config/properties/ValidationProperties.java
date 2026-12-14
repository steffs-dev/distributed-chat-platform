package ru.otus.java.advanced.graduation.chatapi.config.properties;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Свойства валидации пользовательского ввода.
 *
 * <p>Значения по умолчанию отражают текущую политику продукта, но не являются
 * жёсткими минимумами: {@code @Min(1)} позволяет ослабить политику конфигом.
 * Согласованность границ проверяется в конструкторе.</p>
 *
 * @param loginMin    минимальная длина логина (по умолчанию 3)
 * @param loginMax    максимальная длина логина (по умолчанию 20)
 * @param passwordMin минимальная длина пароля (по умолчанию 4)
 * @param nicknameMax максимальная длина никнейма (по умолчанию 50)
 * @param messageMax  максимальная длина сообщения (по умолчанию 4000)
 */
@Validated
@ConfigurationProperties(prefix = "chat.validation")
public record ValidationProperties(
        @DefaultValue("3") @Min(1) @Max(64) int loginMin,
        @DefaultValue("20") @Min(1) @Max(128) int loginMax,
        @DefaultValue("4") @Min(1) @Max(128) int passwordMin,
        @DefaultValue("50") @Min(1) @Max(255) int nicknameMax,
        @DefaultValue("4000") @Min(1) @Max(65536) int messageMax
) {
    public ValidationProperties {
        if (loginMin > loginMax) {
            throw new IllegalArgumentException(
                    "login-min не может превышать login-max");
        }
    }
}
