package ru.otus.java.advanced.graduation.chatapi.user.controller;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatcommon.security.CurrentUserId;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;
import java.util.Map;

/**
 * REST-контроллер профиля пользователя: поиск и смена никнейма.
 *
 * <p>Базовый путь — {@code /api/v1/users}. Идентификатор вызывающего извлекается
 * из JWT ({@link CurrentUserId}) и исключается из поиска, чтобы пользователь
 * не находил самого себя; смену никнейма он применяет только к себе.
 */
@RestController
@RequestMapping("/api/v1/users")
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {

    UserInfoFacade userInfoFacade;
    ValidationProperties validation;
    TextTemplate textTemplate;

    /**
     * Ищет пользователей по логину или никнейму.
     *
     * @param query  поисковая строка для совпадения по логину или никнейму
     * @param userId идентификатор вызывающего, извлекается из JWT; сам вызывающий
     *               исключается из результата
     * @return 200 OK со списком кратких представлений найденных пользователей
     * (пустым, если совпадений нет)
     */
    @GetMapping("/search")
    public ResponseEntity<List<UserSummaryDtoResp>> searchUsers(
            @RequestParam String query, @CurrentUserId String userId) {
        List<UserSummaryDtoResp> users = userInfoFacade.searchUsers(query, userId);
        return ResponseEntity.ok(users);
    }

    /**
     * Меняет никнейм текущего пользователя.
     *
     * <p>Никнейм передаётся в теле как {@code {"nickname": "..."}} и перед
     * сохранением обрезается по краям ({@code trim}).
     *
     * @param userId идентификатор вызывающего, извлекается из JWT
     * @param body   тело запроса, ожидается ключ {@code nickname}
     * @return 200 OK при успехе (тело пустое); 400 с {@code {"message": ...}},
     * если никнейм отсутствует, пустой или длиннее {@code validation.nicknameMax()}
     */
    @PatchMapping("/me/nickname")
    public ResponseEntity<?> updateNickname(@CurrentUserId String userId,
                                            @RequestBody Map<String, String> body) {
        String nickname = body.get("nickname");

        if (nickname == null || nickname.isBlank() || nickname.length() > validation.nicknameMax()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", textTemplate.format("exception.nickname.length",
                            validation.nicknameMax())));
        }
        userInfoFacade.updateNickname(userId, nickname.trim());
        return ResponseEntity.ok().build();
    }
}
