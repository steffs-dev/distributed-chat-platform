package ru.otus.java.advanced.graduation.chatcommon.event;

import lombok.Builder;

/**
 * Команда на принудительное завершение сессии пользователя.
 * Публикуется в Redis Pub/Sub канал "session:terminate".
 *
 * @param userId ID пользователя
 * @param reason Причина (отображается клиенту)
 * @param type   "KICK" (можно перезайти) или "BAN" (нельзя войти)
 */
@Builder
public record SessionTermination(String userId, String reason, String type) {
}
