package ru.otus.java.advanced.graduation.chatapi.user.repository;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Репозиторий для работы с сущностью {@link User}.
 * <p>
 * Расширяет {@link CrudRepository} и добавляет специализированные запросы
 * для аутентификации, управления состоянием, аватарками и поиска пользователей.
 */
public interface UserRepository extends CrudRepository<User, String> {

    /**
     * Находит пользователя по логину.
     *
     * @param login логин пользователя
     * @return {@link Optional} с пользователем или пустой, если не найден
     */
    Optional<User> findByLogin(String login);

    /**
     * Вставляет нового пользователя.
     *
     * @param user пользователь для вставки (все поля должны быть заполнены)
     */
    @Modifying
    @Query("""
            INSERT INTO users (id, login, nickname, password_hash, role, is_active, created_at)
            VALUES (
                    :#{#user.id},
                    :#{#user.login},
                    :#{#user.nickname},
                    :#{#user.passwordHash},
                    :#{#user.role},
                    :#{#user.isActive},
                    :#{#user.createdAt}
                    )
            """)
    void insertUser(@Param("user") User user);

    /**
     * Деактивирует пользователя (устанавливает {@code is_active = FALSE}).
     *
     * @param id идентификатор пользователя
     */
    @Modifying
    @Query("UPDATE users SET is_active = FALSE WHERE id = :id")
    void deactivateUser(@Param("id") String id);

    /**
     * Обновляет время последнего присутствия пользователя.
     *
     * @param now текущее время
     * @param id  идентификатор пользователя
     */
    @Modifying
    @Query("UPDATE users SET last_seen_at = :now WHERE id = :id")
    void updateLastSeen(@Param("now") LocalDateTime now, @Param("id") String id);

    /**
     * Активирует пользователя (устанавливает {@code is_active = TRUE}).
     *
     * @param id идентификатор пользователя
     */
    @Modifying
    @Query("UPDATE users SET is_active = TRUE WHERE id = :id")
    void activateUser(@Param("id") String id);

    /**
     * Ставит пользователя в кик (устанавливает {@code kicked_at}).
     *
     * @param id  идентификатор пользователя
     * @param now время кика
     */
    @Modifying
    @Query("UPDATE users SET kicked_at = :now WHERE id = :id")
    void kickUser(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * Снимает кик с пользователя (обнуляет {@code kicked_at}).
     *
     * @param id идентификатор пользователя
     */
    @Modifying
    @Query("UPDATE users SET kicked_at = NULL WHERE id = :id")
    void resetKick(@Param("id") String id);

    /**
     * Обновляет никнейм пользователя.
     *
     * @param id       идентификатор пользователя
     * @param nickname новый никнейм
     */
    @Modifying
    @Query("UPDATE users SET nickname = :nickname WHERE id = :id")
    void updateNickname(@Param("id") String id, @Param("nickname") String nickname);

    /**
     * Обновляет аватарку пользователя.
     *
     * @param id   идентификатор пользователя
     * @param path путь к новому файлу аватарки в хранилище
     * @param now  время обновления
     */
    @Modifying
    @Query("UPDATE users SET avatar_path = :path, avatar_updated_at = :now WHERE id = :id")
    void updateAvatar(@Param("id") String id,
                      @Param("path") String path,
                      @Param("now") LocalDateTime now);

    /**
     * Удаляет аватарку пользователя (обнуляет путь и время обновления).
     *
     * @param id идентификатор пользователя
     */
    @Modifying
    @Query("UPDATE users SET avatar_path = NULL, avatar_updated_at = NULL WHERE id = :id")
    void clearAvatar(@Param("id") String id);

    /**
     * Ищет активных пользователей по частичному совпадению логина или никнейма.
     * <p>
     * Исключает пользователя с {@code excludeUserId}, сортирует по никнейму,
     * ограничивает 10 результатами.
     *
     * @param query         поисковый запрос (нечувствителен к регистру)
     * @param excludeUserId идентификатор пользователя, которого нужно исключить из результата
     * @return список найденных пользователей (максимум 10)
     */
    @Query("""
            SELECT id, login, nickname, password_hash, role, is_active, created_at, kicked_at, avatar_path, avatar_updated_at
            FROM users
            WHERE (LOWER(login) LIKE LOWER(CONCAT('%', :query, '%')) 
               OR LOWER(nickname) LIKE LOWER(CONCAT('%', :query, '%')))
              AND id != :excludeUserId
              AND is_active = TRUE
            ORDER BY nickname
            LIMIT 10
            """)
    List<User> searchByLoginOrNickname(@Param("query") String query,
                                       @Param("excludeUserId") String excludeUserId);

    /**
     * Возвращает всех пользователей (активных и неактивных), отсортированных по дате создания.
     *
     * @return список всех пользователей
     */
    @Query("SELECT * FROM users ORDER BY created_at DESC")
    List<User> findAllUsersActiveAndInactive();
}
