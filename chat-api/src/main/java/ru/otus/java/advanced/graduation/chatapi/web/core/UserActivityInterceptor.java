package ru.otus.java.advanced.graduation.chatapi.web.core;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Перехватчик HTTP-запросов: определяет пользователя по JWT и обновляет его активность.
 *
 * <p>При валидном Bearer-токене идентификатор пользователя (поле {@code subject} JWT)
 * кладётся в атрибут запроса {@link AppConstants.AuthAttributes#USER_ID}, откуда его читает
 * {@link CurrentUserIdResolver}, а через {@link UserManagementFacade#updateLastSeenAt(String)}
 * не чаще раза в {@code interval} на пользователя обновляется время последней активности.
 *
 * <p>Перехватчик никогда не отклоняет запрос: отсутствие токена пропускается молча,
 * а ошибка его разбора и сбой записи активности — с записью в лог, чтобы недоступность
 * разбора токена или БД не ломала сам запрос. При невалидном токене атрибут пользователя
 * намеренно не выставляется — иначе {@link CurrentUserIdResolver} вернул бы пустой
 * идентификатор вместо повторного разбора заголовка.
 */
@Slf4j
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserActivityInterceptor implements HandlerInterceptor {

    UserManagementFacade facade;
    JwtUtil jwtUtil;
    TextTemplate textTemplate;

    /** Момент последней попытки записи активности по идентификатору пользователя; ключ карты — пользователь, значение — момент попытки. */
    Map<String, Instant> lastSeen = new ConcurrentHashMap<>();
    /** Минимальный интервал между записями {@code lastSeenAt} одного пользователя. */
    final Duration interval = Duration.ofSeconds(60);

    /**
     * Извлекает пользователя из заголовка {@code Authorization} перед обработкой запроса.
     *
     * <p>Без заголовка запрос пропускается без изменений. При невалидном токене ошибка
     * {@link JwtUtil#extractUserIdFromHeader(String)} логируется на уровне WARN, атрибут
     * пользователя не выставляется, и запрос также пропускается. При валидном токене
     * идентификатор записывается в атрибут запроса
     * {@link AppConstants.AuthAttributes#USER_ID}; если с момента последней записи активности
     * прошло не меньше {@code interval}, вызывается
     * {@link UserManagementFacade#updateLastSeenAt(String)} — его сбой логируется
     * и не прерывает запрос.
     *
     * @param request входящий запрос; при валидном токене в него записывается
     *                идентификатор пользователя
     * @param response исходящий ответ; напрямую не используется
     * @param handler выбранный обработчик запроса; напрямую не используется
     * @return всегда {@code true} — запрос не блокируется ни при каких условиях
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            return true;
        }
        String userId;
        try {
            userId = jwtUtil.extractUserIdFromHeader(header);
        } catch (Exception e) {
            log.warn(textTemplate.getClassifiedText(
                            getClass(), "token.parse.fail", TextTemplate.LogType.WARN,
                    e.getMessage()));
            return true;
        }
        request.setAttribute(AppConstants.AuthAttributes.USER_ID, userId);
        Instant now = Instant.now();
        Instant previous = lastSeen.get(userId);
        if (previous == null || Duration.between(previous, now).compareTo(interval) >= 0) {
            lastSeen.put(userId, now);
            try {
                facade.updateLastSeenAt(userId);
            } catch (Exception e) {
                log.warn(textTemplate.getClassifiedText(
                        getClass(), "last-seen-activity.save.failed", TextTemplate.LogType.WARN,
                        e.getMessage()));
            }
        }
        return true;
    }
}
