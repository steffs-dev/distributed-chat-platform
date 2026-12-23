package ru.otus.java.advanced.graduation.chatapi.user.facade;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;

/**
 * Реализация {@link UserInfoFacade}.
 * <p>
 * Предоставляет публичный API для получения базовой информации о пользователе
 * (никнейм, поиск) без раскрытия чувствительных данных. Используется другими
 * модулями (например, message).
 */
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
class UserInfoFacadeImpl implements UserInfoFacade {

    UserService userService;
    TextTemplate textTemplate;

    @Override
    public String getNicknameByUserId(String userId) {
        return userService.findById(userId)
                .map(u -> u.getNickname() != null ? u.getNickname() : u.getLogin())
                .orElse(textTemplate.format("user.unknown-nickname"));
    }

    @Override
    public void updateNickname(String id, String nickname) {
        userService.updateNickname(id, nickname);
    }

    @Override
    public List<UserSummaryDtoResp> searchUsers(@NotNull @Size(min = 2) String query,
                                                String excludeUserId) {
        return userService.searchByLoginOrNickname(query, excludeUserId);
    }
}
