package ru.otus.java.advanced.graduation.chatcommon.exceptions;

/**
 * Ошибка авторизации: пользователь аутентифицирован, но не имеет прав на выполнение операции.
 *
 * <p>Маппится в HTTP 403. Отличается от {@link UnauthorizedException} (401):
 * здесь личность установлена, но доступ запрещён.</p>
 */
public class AccessDeniedException extends RuntimeException {

    /**
     * Создаёт исключение с указанным сообщением.
     *
     * @param message сообщение об ошибке доступа
     */
    public AccessDeniedException(String message) {
        super(message);
    }
}
