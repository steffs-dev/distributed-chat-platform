package ru.otus.java.advanced.graduation.chatapi.web.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

/**
 * Резолвер аргумента {@link CurrentUserId}: подставляет идентификатор текущего
 * пользователя в параметр контроллера.
 *
 * <p>Применяется к параметрам типа {@code String} с аннотацией {@link CurrentUserId}.
 * Сначала возвращается уже извлеченный идентификатор из атрибута запроса
 * {@link AppConstants.AuthAttributes#USER_ID} (его выставляет
 * {@link UserActivityInterceptor}); если атрибута нет, заголовок
 * {@code Authorization} разбирается заново через
 * {@link JwtUtil#extractUserIdFromHeader(String)}.
 *
 * @see UserActivityInterceptor
 * @see CurrentUserId
 */
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CurrentUserIdResolver implements HandlerMethodArgumentResolver {

    JwtUtil jwtUtil;

    /**
     * Проверяет, что параметр помечен {@link CurrentUserId} и имеет тип {@code String}.
     *
     * @param parameter параметр метода контроллера-кандидата на разрешение
     * @return {@code true}, если параметр подходит для разрешения этим резолвером
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUserId.class)
                && String.class.equals(parameter.getParameterType());
    }

    /**
     * Возвращает идентификатор текущего пользователя для параметра контроллера.
     *
     * <p>Приоритет отдаётся атрибуту запроса {@link AppConstants.AuthAttributes#USER_ID},
     * заполненному {@link UserActivityInterceptor}. Если атрибута нет (например, запрос
     * не прошёл через перехватчик или токен не разобрался с первого раза), идентификатор
     * извлекается из заголовка {@code Authorization} через
     * {@link JwtUtil#extractUserIdFromHeader(String)}. Параметры {@code parameter},
     * {@code mav} и {@code binder} напрямую не используются: тип и аннотацию уже проверил
     * {@link #supportsParameter(MethodParameter)}.
     *
     * @param parameter параметр метода контроллера, прошедший проверку
     *                  {@link #supportsParameter(MethodParameter)}
     * @param mav контейнер модели и представления; не используется
     * @param request текущий запрос: источник атрибута пользователя и заголовка
     *                {@code Authorization}
     * @param binder фабрика привязки данных модели; не используется
     * @return идентификатор пользователя (поле {@code subject} JWT)
     * @throws ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException
     *         если атрибута запроса нет, а заголовок {@code Authorization} отсутствует,
     *         не является Bearer-токеном либо токен истёк или невалиден
     */
    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav,
                                  NativeWebRequest request, WebDataBinderFactory binder) {
        Object cached = request.getAttribute(AppConstants.AuthAttributes.USER_ID,
                RequestAttributes.SCOPE_REQUEST);
        if (cached instanceof String userId) { return userId;}
        return jwtUtil.extractUserIdFromHeader(request.getHeader(
                HttpHeaders.AUTHORIZATION));
    }

}
