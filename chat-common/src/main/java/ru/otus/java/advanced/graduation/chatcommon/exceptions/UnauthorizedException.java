package ru.otus.java.advanced.graduation.chatcommon.exceptions;

/**
 * Ошибка аутентификации: учётные данные неверны либо токен отсутствует,
 * повреждён или истёк.
 *
 * <p>Маппится в HTTP 401 — клиент обязан сбросить сессию и показать форму входа.
 * От {@link AccessDeniedException} (403) отличается семантикой: здесь личность
 * не установлена, там — установлена, но операция запрещена.</p>
 */
public class UnauthorizedException extends RuntimeException {

    /**
     * Создаёт исключение с указанным сообщением.
     *
     * @param message сообщение об ошибке аутентификации
     */
    public UnauthorizedException(String message) {
        super(message);
    }
}
