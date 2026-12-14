package ru.otus.java.advanced.graduation.chatapi.user.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserAvatarControllerTest {

    @Mock UserService userService;
    @Mock FileStorage fileStorage;
    @Mock MultipartFile file;
    @Mock Resource resource;
    UserAvatarController controller;

    @BeforeEach
    void setUp() {
        controller = new UserAvatarController(userService, fileStorage);
    }

    @Test
    @DisplayName("uploadAvatar: возвращает Map с avatarUrl")
    void uploadAvatar() {
        when(userService.setAvatar("u-1", file)).thenReturn("/avatar.jpg");

        assertThat(controller.uploadAvatar("u-1", file).getBody())
                .containsEntry("avatarUrl", "/avatar.jpg");
    }

    @Test
    @DisplayName("avatar: user not found → 404")
    void avatarNotFound() {
        when(userService.findById("u-1")).thenReturn(Optional.empty());
        assertThat(controller.avatar("u-1", "u-1", null).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("avatar: avatarPath == null → 404")
    void avatarNoPath() {
        when(userService.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").avatarPath(null).build()));
        assertThat(controller.avatar("u-1", "u-1", null).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("avatar: ресурс не найден → 404")
    void avatarResourceMissing() {
        when(userService.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").avatarPath("/a").build()));
        when(fileStorage.load("/a")).thenReturn(resource);
        when(resource.exists()).thenReturn(false);
        assertThat(controller.avatar("u-1", "u-1", null).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("avatar: etag совпадает → 304")
    void avatarNotModified() {
        User u = User.builder().id("u-1").avatarPath("/a")
                .avatarUpdatedAt(java.time.LocalDateTime.of(2026, 1, 1, 0, 0)).build();
        when(userService.findById("u-1")).thenReturn(Optional.of(u));
        when(fileStorage.load("/a")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);

        String etag = "\"" + u.getAvatarUpdatedAt().toInstant(java.time.ZoneOffset.UTC).toEpochMilli() + "\"";
        ResponseEntity<Resource> resp = controller.avatar("u-1", "u-1", etag);

        assertThat(resp.getStatusCode().value()).isEqualTo(304);
    }

    @Test
    @DisplayName("avatar: успех → 200 + image/jpeg")
    void avatarSuccess() {
        User u = User.builder().id("u-1").avatarPath("/a")
                .avatarUpdatedAt(java.time.LocalDateTime.now()).build();
        when(userService.findById("u-1")).thenReturn(Optional.of(u));
        when(fileStorage.load("/a")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);

        ResponseEntity<Resource> resp = controller.avatar("u-1", "u-1", null);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }
}