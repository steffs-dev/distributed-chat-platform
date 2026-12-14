package ru.otus.java.advanced.graduation.chatapi.user.api;

import java.util.List;

/**
 * Административный фасад модуля пользователей.
 * <p>
 * Предоставляет операции управления пользователями, доступные только администраторам:
 * просмотр полного списка с деталями, деактивация/активация, кик, обновление lastSeen.
 */
public interface UserManagementFacade {

    /**
     * Проверяет, является ли пользователь администратором.
     *
     * @param userId идентификатор пользователя
     * @return {@code true}, если пользователь существует и имеет роль ADMIN
     */
    boolean isAdmin(String userId);

    /**
     * Возвращает список всех пользователей с административным представлением.
     * <p>
     * Включает активных и неактивных, сортирует по дате создания (новые сверху).
     *
     * @return список {@link AdminUserView} со всеми пользователями
     */
    List<AdminUserView> findAllUsers();

    /**
     * Деактивирует пользователя (запрещает вход).
     *
     * @param userId идентификатор пользователя
     */
    void deactivateUser(String userId);

    /**
     * Активирует пользователя (разрешает вход).
     *
     * @param userId идентификатор пользователя
     */
    void activateUser(String userId);

    /**
     * Завершает сессии пользователя.
     *
     * @param userId идентификатор пользователя
     */
    void kickUser(String userId);

    /**
     * Обновляет время последнего присутствия пользователя.
     *
     * @param id идентификатор пользователя
     */
    void updateLastSeenAt(String id);
}
