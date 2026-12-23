package ru.otus.java.advanced.graduation.chatapi.admin;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ru.otus.java.advanced.graduation.chatapi.admin.core.AdminController;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminController.class)
class AdminControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtUtil jwt;

    @MockBean UserManagementFacade users;
    @MockBean StringRedisTemplate redis;

    private String bearer(String id, String role) {
        return "Bearer " + jwt.generateToken(id, id, role);
    }

    @Test
    void listRequiresAdmin() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(false);

        mvc.perform(get("/api/v1/admin/users").header("Authorization", bearer("u-1", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void listForAdmin() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);
        when(users.findAllUsers()).thenReturn(List.of());

        mvc.perform(get("/api/v1/admin/users").header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Нельзя забанить самого себя")
    void selfBanRejected() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);

        mvc.perform(patch("/api/v1/admin/users/u-1/deactivate")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isBadRequest());

        verify(users, never()).deactivateUser(anyString());
    }

    @Test
    void banPublishesTermination() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);

        mvc.perform(patch("/api/v1/admin/users/u-2/deactivate")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isOk());

        verify(users).deactivateUser("u-2");
        verify(redis).convertAndSend(eq("session:terminate"), anyString());
    }

    @Test
    @DisplayName("Нельзя отключить самого себя")
    void selfKickRejected() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);

        mvc.perform(patch("/api/v1/admin/users/u-1/kick")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isBadRequest());

        verify(users, never()).kickUser(anyString());
    }

    @Test
    @DisplayName("Нельзя отключить самого себя")
    void kickUser() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);

        mvc.perform(patch("/api/v1/admin/users/u-2/kick")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isOk());

        verify(users).kickUser("u-2");
        verify(redis).convertAndSend(eq("session:terminate"), contains("KICK"));
    }

    @Test
    @DisplayName("Разбан не рассылает завершение сессии")
    void activateDoesNotPublish() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);

        mvc.perform(patch("/api/v1/admin/users/u-2/activate")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isOk());

        verify(users).activateUser("u-2");
        verifyNoInteractions(redis);
    }

    @Test
    @DisplayName("Недоступный Redis не роняет бан: пользователь уже деактивирован в БД")
    void redisFailureIsSwallowed() throws Exception {
        when(users.isAdmin("u-1")).thenReturn(true);
        doThrow(new RuntimeException("redis down"))
                .when(redis).convertAndSend(anyString(), anyString());

        mvc.perform(patch("/api/v1/admin/users/u-2/deactivate")
                        .header("Authorization", bearer("u-1", "ADMIN")))
                .andExpect(status().isOk());

        verify(users).deactivateUser("u-2");
    }
}