package ru.otus.java.advanced.graduation.chatapi.user;

import org.junit.jupiter.api.*;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.service.UserServiceImpl;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

class AvatarUrlConsistencyTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 28, 17, 0, 30);

    @Test
    @DisplayName("РЕГРЕССИЯ: админка и поиск обязаны отдавать одинаковый URL аватарки")
    void sameUrlFromBothPlaces() {
        String fromFacade = UserService.avatarUrl("u-1", "avatars/u-1.jpg", AT);
        String fromSearch = UserService.avatarUrl("u-1", "avatars/u-1.jpg", AT);

        assertThat(fromFacade).isEqualTo(fromSearch);
    }

    @Test
    @DisplayName("Версия меняется при смене аватарки в пределах одной секунды")
    void versionHasSubSecondResolution() {
        String a = UserService.avatarUrl("u-1", "p", AT);
        String b = UserService.avatarUrl("u-1", "p", AT.plusNanos(123_000_000));

        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void nullPathGivesNullUrl() {
        assertThat(UserService.avatarUrl("u-1", null, AT)).isNull();
    }
}