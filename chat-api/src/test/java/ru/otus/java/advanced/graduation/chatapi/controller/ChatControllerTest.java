package ru.otus.java.advanced.graduation.chatapi.controller;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.otus.java.advanced.graduation.chatapi.controller.core.ChatController;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ChatController.class)
class ChatControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtUtil jwt;

    @MockBean MessageService messageService;
    @MockBean UserManagementFacade userManagementFacade;
    @MockBean ParticipantChecker checker;

    private String bearer(String userId) {
        return "Bearer " + jwt.generateToken(userId, userId, "USER");
    }

    @Test
    void historyWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/conversations/c-1/messages"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Чужой чат читать нельзя — IDOR закрыт")
    void historyOfForeignChatIs403() throws Exception {
        when(checker.isParticipant("c-1", "u-1")).thenReturn(false);

        mvc.perform(get("/api/v1/conversations/c-1/messages").header("Authorization", bearer("u-1")))
                .andExpect(status().isForbidden());

        verify(messageService, never()).history(anyString(), anyInt());
    }

    @Test
    @DisplayName("limit зажимается в допустимый диапазон")
    void limitClamped() throws Exception {
        when(checker.isParticipant("c-1", "u-1")).thenReturn(true);
        when(messageService.history(eq("c-1"), anyInt())).thenReturn(List.of());

        mvc.perform(get("/api/v1/conversations/c-1/messages?limit=-5")
                        .header("Authorization", bearer("u-1")))
                .andExpect(status().isOk());

        verify(messageService).history("c-1", 1);
    }

    @Test
    void deleteOwnMessage() throws Exception {
        when(userManagementFacade.isAdmin("u-1")).thenReturn(false);

        mvc.perform(delete("/api/v1/messages/m-1").header("Authorization", bearer("u-1")))
                .andExpect(status().isNoContent());

        verify(messageService).deleteMessage("m-1", "u-1", false);
    }

    @Test
    void deleteForeignMessageIs403() throws Exception {
        when(userManagementFacade.isAdmin("u-1")).thenReturn(false);
        doThrow(new AccessDeniedException("Удалять может отправитель или администратор"))
                .when(messageService).deleteMessage("m-1", "u-1", false);

        mvc.perform(delete("/api/v1/messages/m-1").header("Authorization", bearer("u-1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").exists());
    }
}