package ru.otus.java.advanced.graduation.chatcommon.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Утилита для работы с JWT-токенами: генерация, парсинг и извлечение.
 *
 * <p>Класс является Spring-компонентом и зависит от {@link JwtProperties} и {@link TextTemplate}.
 * Все публичные методы выбрасывают {@link UnauthorizedException} при обнаружении невалидного,
 * истёкшего или отсутствующего токена.</p>
 */
@Component
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class JwtUtil {

    JwtProperties jwtProperties;
    TextTemplate textTemplate;

    /**
     * Формирует секретный ключ для подписи HMAC-SHA из настроек JWT.
     *
     * @return секретный ключ подписи
     */
    private SecretKey getJwtSigningKey() {
        return Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Генерирует JWT-токен для пользователя.
     *
     * @param userId идентификатор пользователя (subject токена)
     * @param login  логин пользователя
     * @param role   роль пользователя
     * @return сгенерированный JWT-токен в виде строки
     */
    public String generateToken(String userId, String login, String role) {
        return Jwts.builder()
                .subject(userId)
                .claim("login", login)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + jwtProperties.getExpirationInMs()))
                .signWith(getJwtSigningKey())
                .compact();
    }

    /**
     * Проверяет подпись токена и возвращает его payload (claims).
     *
     * @param token JWT-токен
     * @return payload токена ({@link Claims})
     * @throws UnauthorizedException если токен истёк, повреждён или невалиден
     */
    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getJwtSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new UnauthorizedException(textTemplate.format(
                    "exception.token.expired"));
        } catch (JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException(textTemplate.format(
                    "exception.token.invalid"));
        }
    }

    /**
     * Извлекает идентификатор пользователя (subject) из токена.
     *
     * @param token JWT-токен
     * @return идентификатор пользователя
     * @throws UnauthorizedException если токен невалиден или истёк
     */
    public String extractUserId(String token) {
        return parseToken(token).getSubject();
    }

    /**
     * Извлекает роль пользователя из токена.
     *
     * @param token JWT-токен
     * @return роль пользователя
     * @throws UnauthorizedException если токен невалиден или истёк
     */
    public String extractRole(String token) {
        return parseToken(token).get("role", String.class);
    }

    /**
     * Извлекает логин пользователя из токена.
     *
     * @param token JWT-токен
     * @return логин пользователя
     * @throws UnauthorizedException если токен невалиден или истёк
     */
    public String extractLogin(String token) {
        return parseToken(token).get("login", String.class);
    }

    /**
     * Извлекает чистый токен из заголовка Authorization, удаляя префикс Bearer.
     *
     * @param authorizationHeader значение заголовка Authorization
     * @return JWT-токен без префикса Bearer
     * @throws UnauthorizedException если заголовок отсутствует, не содержит префикса Bearer
     *                               или токен пустой
     */
    public String stripBearer(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new UnauthorizedException(
                    textTemplate.format("exception.wrong.header.authorization"));
        }
        String value = authorizationHeader.trim();
        if (!value.regionMatches(true, 0, AppConstants.Headers.BEARER_PREFIX,
                0, AppConstants.Headers.BEARER_PREFIX.length())) {
            throw new UnauthorizedException(
                    textTemplate.format("exception.wrong.header.authorization-bearer"));
        }
        String token = value.substring(AppConstants.Headers.BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throw new UnauthorizedException(
                    textTemplate.format("exception.wrong.header.empty-token"));
        }
        return token;
    }

    /**
     * Извлекает идентификатор пользователя из заголовка Authorization.
     *
     * @param authorizationHeader значение заголовка Authorization
     * @return идентификатор пользователя
     * @throws UnauthorizedException если заголовок или токен невалидны
     */
    public String extractUserIdFromHeader(String authorizationHeader) {
        return extractUserId(stripBearer(authorizationHeader));
    }
}
