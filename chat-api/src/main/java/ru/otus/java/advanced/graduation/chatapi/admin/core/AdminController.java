package ru.otus.java.advanced.graduation.chatapi.admin.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.otus.java.advanced.graduation.chatapi.user.api.AdminUserView;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.enums.SessionStopType;
import ru.otus.java.advanced.graduation.chatcommon.event.SessionTermination;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;
import java.util.Map;

/**
 * REST-контроллер администраторских операций.
 *
 * <p>Все эндпоинты доступны только пользователям с ролью {@code ADMIN}.
 * Авторизация проверяется в методе {@link #validateAdminId(String)}.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminController {

    UserManagementFacade userManagementFacade;
    StringRedisTemplate stringRedisTemplate;
    TextTemplate textTemplate;

    /**
     * Возвращает список всех пользователей.
     *
     * @param adminId идентификатор администратора, извлекается из JWT
     * @return список представлений пользователей для админки
     * @throws AccessDeniedException если вызывающий не является администратором
     */
    @GetMapping("/users")
    public List<AdminUserView> getAllUsers(@CurrentUserId String adminId) {
        validateAdminId(adminId);
        return userManagementFacade.findAllUsers();
    }

    /**
     * Деактивирует пользователя.
     *
     * <p>Пользователь не сможет входить в систему. Сессия пользователя
     * завершается через публикацию события в Redis.
     *
     * @param adminId идентификатор администратора, извлекается из JWT
     * @param id      идентификатор целевого пользователя
     * @return 200 OK при успехе, 400 если администратор пытается деактивировать себя
     * @throws AccessDeniedException если вызывающий не является администратором
     */
    @PatchMapping("/users/{id}/deactivate")
    public ResponseEntity<?> deactivateUser(@CurrentUserId String adminId,
                                            @PathVariable String id) {
        validateAdminId(adminId);
        if (id.equals(adminId)) return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", "Нельзя деактивировать себя"));

        userManagementFacade.deactivateUser(id);
        publishTermination(id,
                textTemplate.format("account.deactivated"),
                SessionStopType.BAN.getType());
        return ResponseEntity.ok().build();
    }

    /**
     * Кикает пользователя (завершает все сессии).
     *
     * <p>Пользователь остаётся активным, но все его текущие сессии
     * завершаются через публикацию события в Redis.
     *
     * @param adminId идентификатор администратора, извлекается из JWT
     * @param id      идентификатор целевого пользователя
     * @return 200 OK при успехе, 400 если администратор пытается кикнуть себя
     * @throws AccessDeniedException если вызывающий не является администратором
     */
    @PatchMapping("/users/{id}/kick")
    public ResponseEntity<Void> kickUser(@CurrentUserId String adminId,
                                         @PathVariable String id) {
        validateAdminId(adminId);
        if (id.equals(adminId)) return ResponseEntity.badRequest().build();

        userManagementFacade.kickUser(id);
        publishTermination(id,
                textTemplate.format("account.kicked"),
                SessionStopType.KICK.getType());
        return ResponseEntity.ok().build();
    }

    /**
     * Активирует ранее деактивированного пользователя.
     *
     * @param adminId идентификатор администратора, извлекается из JWT
     * @param id      идентификатор целевого пользователя
     * @return 200 OK при успехе
     * @throws AccessDeniedException если вызывающий не является администратором
     */
    @PatchMapping("/users/{id}/activate")
    public ResponseEntity<Void> activateUser(@CurrentUserId String adminId,
                                             @PathVariable String id) {
        validateAdminId(adminId);
        userManagementFacade.activateUser(id);
        return ResponseEntity.ok().build();
    }

    /**
     * Проверяет, что пользователь является администратором.
     *
     * @param userId идентификатор пользователя
     * @throws AccessDeniedException если пользователь не администратор
     */
    private void validateAdminId(String userId) {
        if (!userManagementFacade.isAdmin(userId)) {
            throw new AccessDeniedException(
                    textTemplate.format("exception.admin.only"));
        }
    }

    /**
     * Публикует команду завершения сессии в Redis.
     *
     * @param userId идентификатор пользователя, чью сессию завершают
     * @param reason человекочитаемая причина
     * @param type   тип завершения (ban/kick)
     */
    private void publishTermination(String userId, String reason, String type) {
        try {
            String json = JsonUtil.toJson(SessionTermination.builder()
                    .userId(userId)
                    .reason(reason).type(type)
                    .build());

            stringRedisTemplate.convertAndSend(
                    AppConstants.SessionCommands.TERMINATE,
                    json);
        } catch (Exception e) {
            log.error(textTemplate.getClassifiedText(getClass(),
                    "log.publish.session.termination",
                    TextTemplate.LogType.ERROR,
                    e.getMessage()));
        }
    }
}
