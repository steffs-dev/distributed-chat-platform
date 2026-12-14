package ru.otus.java.advanced.graduation.chatapi.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.controller.core.AuthController;
import ru.otus.java.advanced.graduation.chatapi.user.api.*;
import ru.otus.java.advanced.graduation.chatcommon.dto.*;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AuthController.class)
@EnableConfigurationProperties(ValidationProperties.class)
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @MockBean UserService userService;
    @MockBean UserManagementFacade userManagementFacade;

    private String body(String login, String password) throws Exception {
        return json.writeValueAsString(new AuthRequest(login, password));
    }

    @Test
    void registerOk() throws Exception {
        when(userService.findByLogin("newbie")).thenReturn(Optional.empty());
        when(userService.register(any())).thenReturn(AuthResponse.builder()
                .token("t").userId("u-1").nickname("newbie").role("USER").build());

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("newbie", "pass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("t"));
    }

    @Test
    @DisplayName("Границы включительные: логин ровно из 3 символов принимается")
    void minimalLoginAccepted() throws Exception {
        when(userService.findByLogin("abc")).thenReturn(Optional.empty());
        when(userService.register(any())).thenReturn(AuthResponse.builder().token("t").build());

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("abc", "pass")))
                .andExpect(status().isOk());
    }

    @Test
    void shortLoginRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("ab", "pass")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        verify(userService, never()).register(any());
    }

    @Test
    void duplicateLoginRejected() throws Exception {
        when(userService.findByLogin("boss")).thenReturn(Optional.of(mock(ru.otus.java.advanced.graduation.chatapi.user.model.User.class)));

        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(body("boss", "pass")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Неверный пароль → 401, а не 403: клиент должен сбросить сессию")
    void badCredentialsAre401() throws Exception {
        when(userService.login(any())).thenThrow(new UnauthorizedException("Неверный логин или пароль"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(body("boss", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Неверный логин или пароль"));
    }
}