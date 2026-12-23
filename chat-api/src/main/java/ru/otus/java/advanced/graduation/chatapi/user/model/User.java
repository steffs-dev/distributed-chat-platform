package ru.otus.java.advanced.graduation.chatapi.user.model;

import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import ru.otus.java.advanced.graduation.chatcommon.enums.AuthRoles;

import java.time.LocalDateTime;

/**
 * Сущность пользователя, отображаемая на таблицу {@code users}.
 * <p>
 * Хранит идентификатор, учётные данные, роль, статус активности, временные метки
 * и путь к аватарке. Поля неизменяемы (final) и инициализируются через {@link Builder}.
 */
@Getter
@Builder
@AllArgsConstructor
@Table("users")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class User {

    /**
     * Уникальный идентификатор пользователя (UUID).
     */
    @Id
    String id;

    /**
     * Логин (уникальный, используется для входа).
     */
    String login;

    /**
     * Отображаемое имя (никнейм).
     */
    String nickname;

    /**
     * Хеш пароля (bcrypt).
     */
    String passwordHash;

    /**
     * Роль пользователя: {@code USER} или {@code ADMIN}.
     */
    String role;

    /**
     * Флаг активности аккаунта (деактивированные не могут входить).
     */
    boolean isActive;

    /**
     * Момент регистрации аккаунта.
     */
    LocalDateTime createdAt;

    /**
     * Момент кика (если не {@code null} — пользователь в кике).
     */
    LocalDateTime kickedAt;

    /**
     * Время последнего видимого присутствия (heartbeat).
     */
    LocalDateTime lastSeenAt;

    /**
     * Путь к файлу аватарки в хранилище (может быть {@code null}).
     */
    String avatarPath;

    /**
     * Время последнего обновления аватарки (для версионирования/ETag).
     */
    LocalDateTime avatarUpdatedAt;

    /**
     * Проверяет, находится ли пользователь в кике.
     *
     * @return {@code true}, если {@code kickedAt != null}
     */
    public boolean isKicked() {
        return kickedAt != null;
    }

    /**
     * Проверяет, обладает ли пользователь правами администратора.
     *
     * @return {@code true}, если роль совпадает с {@link AuthRoles#ADMIN}
     */
    public boolean isAdmin() {
        return role != null && role.equalsIgnoreCase(AuthRoles.ADMIN.getDescription());
    }
}
