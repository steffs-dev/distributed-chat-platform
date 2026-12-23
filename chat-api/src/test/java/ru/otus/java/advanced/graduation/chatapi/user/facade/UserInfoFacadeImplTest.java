package ru.otus.java.advanced.graduation.chatapi.user.facade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserService;
import ru.otus.java.advanced.graduation.chatapi.user.dto.UserSummaryDtoResp;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserInfoFacadeImplTest {

    @Mock UserService userService;
    @Mock TextTemplate textTemplate;

    UserInfoFacadeImpl facade;

    @BeforeEach
    void setUp() {
        facade = new UserInfoFacadeImpl(userService, textTemplate);
    }

    @Test
    @DisplayName("getNickname: есть nickname → возвращает его")
    void returnsNickname() {
        when(userService.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").login("boss").nickname("Boss").build()));
        assertThat(facade.getNicknameByUserId("u-1")).isEqualTo("Boss");
    }

    @Test
    @DisplayName("getNickname: nickname == null → login")
    void fallsBackToLogin() {
        when(userService.findById("u-1")).thenReturn(Optional.of(
                User.builder().id("u-1").login("boss").nickname(null).build()));
        assertThat(facade.getNicknameByUserId("u-1")).isEqualTo("boss");
    }

    @Test
    @DisplayName("getNickname: user отсутствует → локальная заглушка")
    void unknownUser() {
        when(userService.findById("ghost")).thenReturn(Optional.empty());
        when(textTemplate.format("user.unknown-nickname")).thenReturn("Unknown");
        assertThat(facade.getNicknameByUserId("ghost")).isEqualTo("Unknown");
    }

    @Test
    @DisplayName("searchUsers делегирует")
    void searchDelegates() {
        UserSummaryDtoResp r = UserSummaryDtoResp.builder().id("u-1").build();
        when(userService.searchByLoginOrNickname("bo", "u-1")).thenReturn(List.of(r));
        assertThat(facade.searchUsers("bo", "u-1")).containsExactly(r);
    }

    @Test
    @DisplayName("updateNickname делегирует")
    void updateNicknameDelegates() {
        facade.updateNickname("u-1", "New");
        verify(userService).updateNickname("u-1", "New");
    }
}