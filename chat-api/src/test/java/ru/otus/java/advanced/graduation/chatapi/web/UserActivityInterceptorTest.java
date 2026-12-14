package ru.otus.java.advanced.graduation.chatapi.web;

import org.junit.jupiter.api.*;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.*;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserManagementFacade;
import ru.otus.java.advanced.graduation.chatapi.web.core.UserActivityInterceptor;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.security.*;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserActivityInterceptorTest {

    private UserManagementFacade facade;
    private JwtUtil jwt;
    private UserActivityInterceptor interceptor;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        TextTemplate tt = new TextTemplate(ms);

        JwtProperties props = new JwtProperties();
        props.setSecret("unit-test-secret-key-at-least-32-bytes-long-123");
        jwt = new JwtUtil(props, tt);
        facade = mock(UserManagementFacade.class);
        interceptor = new UserActivityInterceptor(facade, jwt, tt);
    }

    @Test
    @DisplayName("Валидный токен кладётся в атрибут запроса для резолвера")
    void cachesUserId() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + jwt.generateToken("u-1", "bob", "USER"));

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        assertThat(req.getAttribute(AppConstants.AuthAttributes.USER_ID)).isEqualTo("u-1");
        verify(facade).updateLastSeenAt("u-1");
    }

    @Test
    @DisplayName("РЕГРЕССИЯ: битый токен НЕ должен класть пустую строку — иначе резолвер вернёт ''")
    void brokenTokenLeavesAttributeUnset() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer garbage");

        interceptor.preHandle(req, new MockHttpServletResponse(), new Object());

        assertThat(req.getAttribute(AppConstants.AuthAttributes.USER_ID)).isNull();
        verifyNoInteractions(facade);
    }

    @Test
    void noHeaderIsPassthrough() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
        verifyNoInteractions(facade);
    }

    @Test
    @DisplayName("Активность отмечается не чаще раза в минуту на пользователя")
    void throttlesLastSeen() {
        String header = "Bearer " + jwt.generateToken("u-1", "bob", "USER");

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.addHeader("Authorization", header);
            interceptor.preHandle(req, new MockHttpServletResponse(), new Object());
        }

        verify(facade, times(1)).updateLastSeenAt("u-1");
    }

    @Test
    @DisplayName("Сбой записи last_seen не ломает запрос")
    void lastSeenFailureIsSwallowed() {
        doThrow(new RuntimeException("db down")).when(facade).updateLastSeenAt(anyString());
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer " + jwt.generateToken("u-1", "bob", "USER"));

        assertThat(interceptor.preHandle(req, new MockHttpServletResponse(), new Object())).isTrue();
    }
}