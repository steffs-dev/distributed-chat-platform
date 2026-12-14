package ru.otus.java.advanced.graduation.chatapi.web.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Веб-конфигурация chat-api: подключение сквозных компонентов HTTP-слоя.
 *
 * <p>Регистрирует {@link UserActivityInterceptor} на маршрутах {@code /api/v1/**}
 * и {@link CurrentUserIdResolver} в качестве резолвера аргументов контроллеров.
 * Единый маппинг ошибок в ответы здесь не настраивается — им занимается
 * {@link GlobalExceptionHandler}.
 */
@Configuration
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class WebConfig implements WebMvcConfigurer {

    UserActivityInterceptor interceptor;
    CurrentUserIdResolver currentUserIdResolver;

    /**
     * Применяет перехватчик активности пользователя ко всем API-эндпоинтам.
     *
     * @param registry реестр перехватчиков Spring MVC; {@link UserActivityInterceptor}
     *                 регистрируется на шаблоны {@code /api/v1/**}
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor).addPathPatterns("/api/v1/**");
    }

    /**
     * Регистрирует резолвер идентификатора текущего пользователя.
     *
     * <p>После регистрации параметр контроллера типа {@code String} с аннотацией
     * {@code @CurrentUserId} заполняется идентификатором аутентифицированного
     * пользователя (см. {@link CurrentUserIdResolver}).
     *
     * @param resolvers список резолверов аргументов Spring MVC, в который
     *                  добавляется {@link CurrentUserIdResolver}
     */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers){
        resolvers.add(currentUserIdResolver);
    }
}
