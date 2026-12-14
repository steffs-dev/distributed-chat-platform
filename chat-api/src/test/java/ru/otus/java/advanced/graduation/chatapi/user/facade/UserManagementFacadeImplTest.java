package ru.otus.java.advanced.graduation.chatapi.user.facade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.otus.java.advanced.graduation.chatapi.user.api.AdminUserView;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserManagementFacadeImplTest {

    @Mock UserService userService;

    UserManagementFacadeImpl facade;

    @BeforeEach
    void setUp() {
        facade = new UserManagementFacadeImpl(userService);
    }

    @Test
    @DisplayName("isAdmin делегирует")
    void isAdminDelegates() {
        when(userService.isAdmin("u-1")).thenReturn(true);
        assertThat(facade.isAdmin("u-1")).isTrue();
    }

    @Test
    @DisplayName("findAllUsers маппит в AdminUserView")
    void findAllUsersMaps() {
        User u = User.builder().id("u-1").login("boss").nickname("Boss").role("USER")
                .isActive(true).kickedAt(null).lastSeenAt(LocalDateTime.now())
                .avatarPath(null).avatarUpdatedAt(null).build();
        when(userService.findAllUsersActiveAndInactive()).thenReturn(List.of(u));

        List<AdminUserView> result = facade.findAllUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).login()).isEqualTo("boss");
    }

    @Test
    @DisplayName("deactivate/activate/kick/updateLastSeen делегируют")
    void delegatesAllMutations() {
        facade.deactivateUser("u-1");
        facade.activateUser("u-1");
        facade.kickUser("u-1");
        facade.updateLastSeenAt("u-1");

        verify(userService).deactivateUser("u-1");
        verify(userService).activateUser("u-1");
        verify(userService).kickUser("u-1");
        verify(userService).updateLastSeenAt("u-1");
    }
}