package ru.otus.java.advanced.graduation.chatapi.user.api;

import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;

import java.util.List;

/**
 * Публичный контракт модуля 'user' для получения базовой информации о пользователе.
 * <p>
 * Другие модули (например, 'message') могут зависеть только от этого интерфейса.
 * Реализация — UserInfoFacadeImpl.
 */
public interface UserInfoFacade {

    /**
     * Возвращает никнейм пользователя по его ID.
     * <p>
     * Если пользователь не найден или никнейм не задан, возвращает "Unknown".
     *
     * @param userId идентификатор пользователя
     * @return никнейм или "Unknown"
     */
    String getNicknameByUserId(String userId);

    /**
     * Обновляет никнейм пользователя.
     *
     * @param id       идентификатор пользователя
     * @param nickname новый никнейм (уже отвалидированный)
     */
    void updateNickname(String id, String nickname);

    /**
     * Ищет пользователей по логину или никнейму для автокомплита/списков.
     *
     * @param query         поисковый запрос (минимум 2 символа)
     * @param excludeUserId идентификатор пользователя, которого исключить из результата
     * @return список кратких представлений найденных пользователей (максимум 10)
     */
    List<UserSummaryDtoResp> searchUsers(String query, String excludeUserId);
}
