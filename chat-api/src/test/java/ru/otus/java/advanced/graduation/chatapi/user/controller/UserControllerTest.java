package ru.otus.java.advanced.graduation.chatapi.user.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock UserInfoFacade userInfoFacade;
    @Mock ValidationProperties validation;
    @Mock TextTemplate textTemplate;
    UserController controller;

    @BeforeEach
    void setUp() {
        controller = new UserController(userInfoFacade, validation, textTemplate);
    }

    @Test
    @DisplayName("searchUsers делегирует")
    void searchDelegates() {
        UserSummaryDtoResp r = UserSummaryDtoResp.builder().id("u-1").build();
        when(userInfoFacade.searchUsers("bo", "u-1")).thenReturn(List.of(r));

        ResponseEntity<List<UserSummaryDtoResp>> resp = controller.searchUsers("bo", "u-1");

        assertThat(resp.getBody()).containsExactly(r);
    }

    @Test
    @DisplayName("updateNickname: null → 400 с сообщением")
    void updateNicknameNull() {
        when(validation.nicknameMax()).thenReturn(50);
        when(textTemplate.format(anyString(), any())).thenReturn("msg");

        ResponseEntity<?> resp = controller.updateNickname("u-1", Map.of());

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @DisplayName("updateNickname: blank → 400")
    void updateNicknameBlank() {
        when(validation.nicknameMax()).thenReturn(50);
        when(textTemplate.format(anyString(), any())).thenReturn("msg");

        ResponseEntity<?> resp = controller.updateNickname("u-1", Map.of("nickname", "  "));

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @DisplayName("updateNickname: слишком длинный → 400")
    void updateNicknameTooLong() {
        when(validation.nicknameMax()).thenReturn(3);
        when(textTemplate.format(anyString(), any())).thenReturn("msg");

        ResponseEntity<?> resp = controller.updateNickname("u-1", Map.of("nickname", "verylong"));

        assertThat(resp.getStatusCode().value()).isEqualTo(400);
    }

    @Test
    @DisplayName("updateNickname: успех → 200 + facade с trimmed nickname")
    void updateNicknameSuccess() {
        when(validation.nicknameMax()).thenReturn(50);

        ResponseEntity<?> resp = controller.updateNickname("u-1", Map.of("nickname", "  New  "));

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        verify(userInfoFacade).updateNickname("u-1", "New");
    }
}