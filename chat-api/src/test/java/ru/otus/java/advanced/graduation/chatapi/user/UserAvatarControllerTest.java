package ru.otus.java.advanced.graduation.chatapi.user;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.FileSystemResource;
import org.springframework.test.web.servlet.MockMvc;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.user.api.*;
import ru.otus.java.advanced.graduation.chatapi.user.controller.UserAvatarController;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = UserAvatarController.class)
class UserAvatarControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtUtil jwt;

    @MockBean UserService userService;
    @MockBean FileStorage fileStorage;
    @MockBean UserManagementFacade userManagementFacade;

    private Path image;

    @BeforeEach
    void setUp() throws Exception {
        image = Files.createTempFile("avatar", ".jpg");
        Files.write(image, new byte[]{1, 2, 3});
    }

    private String bearer(String id) {
        return "Bearer " + jwt.generateToken(id, id, "USER");
    }

    private User withAvatar(String id) {
        return User.builder().id(id).login(id).nickname(id).passwordHash("x")
                .role("USER").isActive(true).createdAt(LocalDateTime.now())
                .avatarPath("avatars/" + id + ".jpg")
                .avatarUpdatedAt(LocalDateTime.of(2026, 11, 28, 17, 0)).build();
    }

    @Test
    @DisplayName("Отдаётся аватарка ВЛАДЕЛЬЦА из path, а не того, кто запросил")
    void servesOwnerNotViewer() throws Exception {
        when(userService.findById("owner")).thenReturn(Optional.of(withAvatar("owner")));
        when(fileStorage.load("avatars/owner.jpg")).thenReturn(new FileSystemResource(image));

        mvc.perform(get("/api/v1/users/owner/avatar").header("Authorization", bearer("viewer")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().exists("ETag"));

        verify(userService).findById("owner");
        verify(userService, never()).findById("viewer");
    }

    @Test
    void noAvatarIs404() throws Exception {
        when(userService.findById("owner")).thenReturn(Optional.of(
                User.builder().id("owner").login("o").nickname("o").passwordHash("x")
                        .role("USER").isActive(true).createdAt(LocalDateTime.now()).build()));

        mvc.perform(get("/api/v1/users/owner/avatar").header("Authorization", bearer("viewer")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Повторный запрос с If-None-Match даёт 304 без тела")
    void conditionalRequestReturns304() throws Exception {
        when(userService.findById("owner")).thenReturn(Optional.of(withAvatar("owner")));
        when(fileStorage.load(anyString())).thenReturn(new FileSystemResource(image));

        String etag = mvc.perform(get("/api/v1/users/owner/avatar")
                        .header("Authorization", bearer("viewer")))
                .andReturn().getResponse().getHeader("ETag");

        mvc.perform(get("/api/v1/users/owner/avatar")
                        .header("Authorization", bearer("viewer"))
                        .header("If-None-Match", etag))
                .andExpect(status().isNotModified());
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/users/owner/avatar"))
                .andExpect(status().isUnauthorized());
    }
}