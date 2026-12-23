package ru.otus.java.advanced.graduation.chatcommon.checker;

import java.util.List;

/**
 * Проверка прав участия и записи в чат.
 * Реализации определяют, является ли пользователь участником беседы
 * и имеет ли право отправлять сообщения.
 */
public interface ParticipantChecker {

    /**
     * Проверяет, является ли пользователь участником указанной беседы.
     *
     * @param conversationId идентификатор беседы
     * @param participantId  идентификатор пользователя
     * @return true, если пользователь участник беседы
     */
    boolean isParticipant(String conversationId, String participantId);

    /**
     * Возвращает список идентификаторов всех участников беседы.
     *
     * @param conversationId идентификатор беседы
     * @return список идентификаторов участников
     */
    List<String> getParticipantIds(String conversationId);

    /**
     * Проверяет, может ли пользователь отправлять сообщения в беседу.
     *
     * @param conversationId идентификатор беседы
     * @param participantId  идентификатор пользователя
     * @return true, если у пользователя есть право на запись
     */
    boolean canWrite(String conversationId, String participantId);

    /**
     * Проверяет, является ли чат системным чатом (broadcast).
     * В таких чатах писать могут только авторы/владельцы.
     *
     * @param conversationId идентификатор чата
     * @return true, если чат системный
     */
    boolean isBroadcast(String conversationId);
}
