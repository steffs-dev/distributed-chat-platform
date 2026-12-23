package ru.otus.java.advanced.graduation.chatapi.user.api;

import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthRequest;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthResponse;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * Основной сервисный интерфейс модуля пользователей.
 * <p>
 * Предоставляет операции аутентификации, управления профилем, аватарками,
 * администрирования и поиска. Реализация — {@link ru.otus.java.advanced.graduation.chatapi.user.service.UserServiceImpl}.
 */
public interface UserService {

    /**
     * Находит пользователя по идентификатору.
     *
     * @param id идентификатор пользователя
     * @return {@link Optional} с пользователем или пустой, если не найден
     */
    Optional<User> findById(String id);

    /**
     * Находит пользователя по логину.
     *
     * @param login логин пользователя
     * @return {@link Optional} с пользователем или пустой, если не найден
     */
    Optional<User> findByLogin(String login);

    /**
     * Создаёт и сохраняет нового пользователя на основе запроса регистрации.
     * <p>
     * Валидирует длину логина и пароля, хеширует пароль, назначает роль USER.
     *
     * @param request данные регистрации (логин, пароль)
     * @return созданный пользователь
     * @throws IllegalArgumentException если логин или пароль не проходят валидацию
     */
    User save(AuthRequest request);

    /**
     * Регистрирует нового пользователя и возвращает токен доступа.
     *
     * @param request данные регистрации
     * @return ответ с JWT токеном и данными пользователя
     */
    AuthResponse register(AuthRequest request);

    /**
     * Аутентифицирует пользователя и возвращает токен доступа.
     * <p>
     * Если пользователь был в кике — кик снимается автоматически.
     *
     * @param request учётные данные (логин, пароль)
     * @return ответ с JWT токеном и данными пользователя
     * @throws UnauthorizedException если логин/пароль неверны
     * @throws AccessDeniedException если аккаунт деактивирован
     */
    AuthResponse login(AuthRequest request);

    /**
     * Загружает аватарку для пользователя.
     * <p>
     * Принимает изображение, обрезает в квадрат, конвертирует в JPEG,
     * сохраняет в хранилище, обновляет путь в БД. Предыдущая аватарка удаляется.
     *
     * @param userId идентификатор пользователя
     * @param file   загружаемый файл изображения
     * @return публичный URL аватарки с версией (timestamp) для кеш-бастинга
     * @throws IllegalArgumentException если пользователь не найден, файл пуст,
     *                                  превышает лимит размера, не является изображением или не читается
     * @throws IllegalStateException    если не удалось сохранить файл
     */
    String setAvatar(String userId, MultipartFile file);

    /**
     * Удаляет аватарку пользователя.
     *
     * @param userId идентификатор пользователя
     * @throws IllegalArgumentException если пользователь не найден
     */
    void clearAvatar(String userId);

    /**
     * Формирует публичный URL аватарки с версионированием.
     * <p>
     * URL содержит timestamp последнего обновления для инвалидации кеша клиента.
     *
     * @param userId    идентификатор пользователя
     * @param path      путь к файлу в хранилище (может быть {@code null})
     * @param updatedAt время последнего обновления (может быть {@code null})
     * @return URL аватарки вида {@code /api/v1/users/{userId}/avatar?v={timestamp}}
     * или {@code null}, если путь не задан
     */
    static String avatarUrl(String userId, String path, LocalDateTime updatedAt) {
        if (path == null) return null;
        long value = updatedAt == null ? 0L
                : updatedAt.toInstant(ZoneOffset.UTC).toEpochMilli();
        return "/api/v1/users/" + userId + "/avatar?v=" + value;
    }

    /**
     * Завершает сессии пользователя.
     *
     * @param id идентификатор пользователя
     */
    void kickUser(String id);

    /**
     * Деактивирует пользователя.
     *
     * @param id идентификатор пользователя
     */
    void deactivateUser(String id);

    /**
     * Активирует пользователя.
     *
     * @param id идентификатор пользователя
     */
    void activateUser(String id);

    /**
     * Обновляет никнейм пользователя.
     *
     * @param id       идентификатор пользователя
     * @param nickname новый никнейм
     */
    void updateNickname(String id, String nickname);

    /**
     * Обновляет время последнего присутствия пользователя.
     *
     * @param id идентификатор пользователя
     */
    void updateLastSeenAt(String id);

    /**
     * Проверяет, является ли пользователь администратором.
     *
     * @param id идентификатор пользователя
     * @return {@code true}, если пользователь существует и имеет роль ADMIN
     */
    boolean isAdmin(String id);

    /**
     * Ищет пользователей по логину или никнейму для автокомплита/списков.
     *
     * @param query         поисковый запрос
     * @param excludeUserId идентификатор пользователя, которого исключить из результата
     * @return список кратких представлений пользователей (максимум 10)
     */
    List<UserSummaryDtoResp> searchByLoginOrNickname(String query, String excludeUserId);

    /**
     * Возвращает всех пользователей (активных и неактивных) для админки.
     *
     * @return список всех пользователей, отсортированных по дате создания (новые сверху)
     */
    List<User> findAllUsersActiveAndInactive();
}
