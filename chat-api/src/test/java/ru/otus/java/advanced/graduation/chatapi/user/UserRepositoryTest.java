package ru.otus.java.advanced.graduation.chatapi.user;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class UserRepositoryTest extends AbstractContainerTest {
    @Autowired UserRepository users;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 28, 12, 0);

    private User user(String id, String login, String nickname, boolean active) {
        return User.builder().id(id).login(login).nickname(nickname)
                .passwordHash("x").role("USER").isActive(active).createdAt(now).build();
    }

    @Test
    @DisplayName("SpEL-вставка корректно маппит isActive и все поля")
    void insertRoundTrip() {
        users.insertUser(user("ur-1", "alice", "Alice", true));

        User loaded = users.findById("ur-1").orElseThrow();
        assertThat(loaded.getLogin()).isEqualTo("alice");
        assertThat(loaded.isActive()).isTrue();
        assertThat(loaded.getAvatarPath()).isNull();
        assertThat(loaded.isAdmin()).isFalse();
    }

    @Test
    void findByLogin() {
        users.insertUser(user("ur-2", "bob", "Bob", true));
        assertThat(users.findByLogin("bob")).isPresent();
        assertThat(users.findByLogin("BOB")).isEmpty();   // регистр значим
    }

    @Test
    @DisplayName("Поиск: без регистра, без себя, только активные, не больше 10")
    void searchFilters() {
        users.insertUser(user("ur-me", "me", "Me", true));
        users.insertUser(user("ur-a", "anna", "Anna", true));
        users.insertUser(user("ur-b", "ban", "ANNA-BANNED", false));
        for (int i = 0; i < 15; i++) {
            users.insertUser(user("ur-x" + i, "anna" + i, "Anna" + i, true));
        }

        var found = users.searchByLoginOrNickname("ANN", "ur-me");

        assertThat(found).hasSize(10);
        assertThat(found).extracting(User::getId).doesNotContain("ur-me", "ur-b");
        assertThat(found).allSatisfy(u -> assertThat(u.isActive()).isTrue());
    }

    @Test
    void avatarLifecycle() {
        users.insertUser(user("ur-3", "carl", "Carl", true));

        users.updateAvatar("ur-3", "avatars/ur-3-a.jpg", now);
        assertThat(users.findById("ur-3").orElseThrow().getAvatarPath()).isEqualTo("avatars/ur-3-a.jpg");
        assertThat(users.findById("ur-3").orElseThrow().getAvatarUpdatedAt()).isEqualTo(now);

        users.clearAvatar("ur-3");
        assertThat(users.findById("ur-3").orElseThrow().getAvatarPath()).isNull();
        assertThat(users.findById("ur-3").orElseThrow().getAvatarUpdatedAt()).isNull();
    }

    @Test
    void kickAndReset() {
        users.insertUser(user("ur-4", "dave", "Dave", true));

        users.kickUser("ur-4", now);
        assertThat(users.findById("ur-4").orElseThrow().isKicked()).isTrue();

        users.resetKick("ur-4");
        assertThat(users.findById("ur-4").orElseThrow().isKicked()).isFalse();
    }

    @Test
    void deactivateActivateAndLastSeen() {
        users.insertUser(user("ur-5", "eve", "Eve", true));

        users.deactivateUser("ur-5");
        assertThat(users.findById("ur-5").orElseThrow().isActive()).isFalse();

        users.activateUser("ur-5");
        assertThat(users.findById("ur-5").orElseThrow().isActive()).isTrue();

        users.updateLastSeen(now, "ur-5");
        assertThat(users.findById("ur-5").orElseThrow().getLastSeenAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Админский список включает деактивированных, свежие вперёд")
    void findAllIncludesInactive() {
        users.insertUser(user("ur-6", "old", "Old", false));
        users.insertUser(User.builder().id("ur-7").login("new").nickname("New")
                .passwordHash("x").role("USER").isActive(true)
                .createdAt(now.plusDays(1)).build());

        assertThat(users.findAllUsersActiveAndInactive())
                .extracting(User::getId)
                .containsSubsequence("ur-7", "ur-6");
    }
}