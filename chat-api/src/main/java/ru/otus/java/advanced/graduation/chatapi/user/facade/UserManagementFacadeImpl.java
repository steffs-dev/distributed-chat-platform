package ru.otus.java.advanced.graduation.chatapi.user.facade;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.api.AdminUserView;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;

import java.util.List;

/**
 * Реализация {@link UserManagementFacade}.
 * <p>
 * Делегирует административные операции {@link UserService}, преобразуя
 * доменные сущности {@link ru.otus.java.advanced.graduation.chatapi.user.model.User}
 * в административное представление {@link AdminUserView}.
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
class UserManagementFacadeImpl implements UserManagementFacade {

    UserService userService;

    @Override
    public boolean isAdmin(String userId) {
        return userService.isAdmin(userId);
    }

    @Override
    public List<AdminUserView> findAllUsers() {
        return userService.findAllUsersActiveAndInactive().stream()
                .map(u -> AdminUserView.builder()
                        .id(u.getId())
                        .login(u.getLogin())
                        .nickname(u.getNickname())
                        .role(u.getRole())
                        .isActive(u.isActive())
                        .kickedAt(u.getKickedAt())
                        .lastSeenAt(u.getLastSeenAt())
                        .avatarUrl(UserService.avatarUrl(u.getId(), u.getAvatarPath(), u.getAvatarUpdatedAt()))
                        .build()
                ).toList();
    }

    @Override
    public void deactivateUser(String userId) {
        userService.deactivateUser(userId);
    }

    @Override
    public void activateUser(String userId) {
        userService.activateUser(userId);
    }

    @Override
    public void kickUser(String userId) {
        userService.kickUser(userId);
    }

    @Override
    public void updateLastSeenAt(String id) {
        userService.updateLastSeenAt(id);
    }
}
