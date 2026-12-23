package ru.otus.java.advanced.graduation.chatcommon.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ResourceBundleMessageSource;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtProperties;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.Locale;

import static org.assertj.core.api.Assertions.*;


public class JwtUtilTest {
    private JwtUtil jwt;
    private JwtProperties props;

    private static TextTemplate templates() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        return new TextTemplate(ms);
    }

    @BeforeEach
    void setUp() {
        props = new JwtProperties();
        props.setSecret("unit-test-secret-key-at-least-32-bytes-long-123");
        props.setExpirationInMs(60_000);
        jwt = new JwtUtil(props, templates());
    }

    @Test
    @DisplayName("Токен содержит subject, login и role")
    void roundTrip() {
        String token = jwt.generateToken("u-1", "boss", "ADMIN");

        assertThat(jwt.extractUserId(token)).isEqualTo("u-1");
        assertThat(jwt.extractLogin(token)).isEqualTo("boss");
        assertThat(jwt.extractRole(token)).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Истёкший токен → UnauthorizedException, а не 500")
    void expired() {
        props.setExpirationInMs(-1_000);
        String token = jwt.generateToken("u-1", "boss", "USER");

        assertThatThrownBy(() -> jwt.extractUserId(token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Подпись другим ключом не проходит проверку")
    void tamperedSignature() {
        String token = jwt.generateToken("u-1", "boss", "USER");
        props.setSecret("another-secret-key-at-least-32-bytes-long-456");

        assertThatThrownBy(() -> jwt.extractUserId(token))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void garbageToken() {
        assertThatThrownBy(() -> jwt.extractUserId("not-a-jwt"))
                .isInstanceOf(UnauthorizedException.class);
    }

    @ParameterizedTest
    @DisplayName("stripBearer принимает схему в любом регистре и лишние пробелы")
    @ValueSource(strings = {"Bearer abc", "bearer abc", "BEARER abc", "  Bearer   abc  "})
    void stripBearerValid(String header) {
        assertThat(jwt.stripBearer(header))
                .isEqualTo("abc");
    }

    @ParameterizedTest
    @DisplayName("stripBearer отвергает пустой/чужой заголовок")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "Basic abc", "Bearer ", "abc"})
    void stripBearerInvalid(String header) {
        assertThatThrownBy(() -> jwt.stripBearer(header))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("stripBearer бросает UnauthorizedException, если после Bearer-префикса нет токена")
    void stripBearerThrowsOnEmptyToken() {
        String header = AppConstants.Headers.BEARER_PREFIX;

        assertThatThrownBy(() -> jwt.stripBearer(header))
                .isInstanceOf(UnauthorizedException.class)
                .extracting(Throwable::getMessage)
                .asString()
                .containsAnyOf(
                        "exception.wrong.header.empty-token",
                        "Пустой токен");
    }

    @Test
    @DisplayName("stripBearer обрезает пробелы после префикса и тоже бросает на пустом токене")
    void stripBearerThrowsOnWhitespaceOnlyToken() {
        String header = AppConstants.Headers.BEARER_PREFIX + "   ";

        assertThatThrownBy(() -> jwt.stripBearer(header))
                .isInstanceOf(UnauthorizedException.class)
                .asString()
                .containsAnyOf(
                        "exception.wrong.header.empty-token",
                        "Пустой токен");
    }

    @Test
    @DisplayName("stripBearer нечувствителен к регистру Bearer и бросает на пустом токене")
    void stripBearerCaseInsensitive() {
        String header = AppConstants.Headers.BEARER_PREFIX.toLowerCase(Locale.ROOT);

        assertThatThrownBy(() -> jwt.stripBearer(header))
                .isInstanceOf(UnauthorizedException.class)
                .asString()
                .containsAnyOf(
                        "exception.wrong.header.empty-token",
                        "Пустой токен");
    }

    @Test
    void extractFromHeader() {
        String token = jwt.generateToken("u-9", "nick", "USER");
        assertThat(jwt.extractUserIdFromHeader("Bearer " + token)).isEqualTo("u-9");
    }
}
