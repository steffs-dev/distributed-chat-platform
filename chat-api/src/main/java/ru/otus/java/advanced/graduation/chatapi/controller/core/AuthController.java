package ru.otus.java.advanced.graduation.chatapi.controller.core;

import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthRequest;
import ru.otus.java.advanced.graduation.chatcommon.dto.AuthResponse;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;


/**
 * REST-контроллер аутентификации.
 *
 * <p>Эндпоинты регистрации и входа по логину и паролю, базовый путь — {@code /api/v1/auth}.
 * Оба возвращают {@link AuthResponse} с JWT-токеном. Регистрация дополнительно
 * проверяет длину логина и пароля и уникальность логина до вызова {@link UserService}.
 */
@RestController
@RequestMapping("/api/v1/auth")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {

    UserService userService;
    TextTemplate textTemplate;
    ValidationProperties validation;

    /**
     * Регистрирует нового пользователя.
     *
     * <p>Проверки длины логина и пароля и уникальности логина выполняются здесь,
     * до создания пользователя, чтобы вернуть 400 с локализованным сообщением,
     * а не допустить дубль в базе.
     *
     * @param request логин и пароль создаваемой учётной записи
     * @return 200 OK с {@link AuthResponse}: токеном и данными нового пользователя
     * @throws IllegalArgumentException если логин пустой или вне диапазона
     *                                  {@code [loginMin, loginMax]}, пароль короче {@code passwordMin},
     *                                  либо логин уже занят
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody AuthRequest request) {
        if (!isLoginValid(request)) {
            throw new IllegalArgumentException(textTemplate.format(
                    "exception.login.length",
                    validation.loginMin(), validation.loginMax()));
        }
        if (!isPasswordValid(request)) {
            throw new IllegalArgumentException(textTemplate.format(
                    "exception.password.length",
                    validation.passwordMin()));
        }

        if (userService.findByLogin(request.login()).isPresent()) {
            throw new IllegalArgumentException(textTemplate.format(
                    "exception.login.duplicate"));
        }
        AuthResponse authResponse = userService.register(request);
        return ResponseEntity.ok(authResponse);
    }

    /**
     * Аутентифицирует пользователя по логину и паролю.
     *
     * @param request логин и пароль для проверки
     * @return 200 OK с {@link AuthResponse}: свежим JWT-токеном и данными пользователя
     * @throws UnauthorizedException если пользователь не найден или пароль неверен
     * @throws AccessDeniedException если учётная запись деактивирована
     */
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody AuthRequest request) {
        AuthResponse response = userService.login(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Проверяет длину логина по настроенным границам (включительно).
     *
     * @param request запрос регистрации
     * @return {@code true}, если логин непустой и его длина в [loginMin, loginMax]
     */
    private boolean isLoginValid(AuthRequest request) {
        String login = request.login();
        return login != null && !login.isBlank()
                && login.length() >= validation.loginMin()
                && login.length() <= validation.loginMax();
    }

    /**
     * Проверяет минимальную длину пароля (включительно).
     *
     * @param request запрос регистрации
     * @return {@code true}, если пароль непустой и не короче passwordMin
     */
    private boolean isPasswordValid(AuthRequest request) {
        String pwd = request.password();
        return pwd != null && !pwd.isBlank()
                && pwd.length() >= validation.passwordMin();
    }
}
