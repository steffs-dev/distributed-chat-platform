package ru.otus.java.advanced.graduation.chatapi.web;

import org.junit.jupiter.api.*;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.*;
import ru.otus.java.advanced.graduation.chatapi.web.core.GlobalExceptionHandler;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.*;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    @RestController
    @RequestMapping("/t")
    static class Throwing {
        @GetMapping("/bad") void bad() { throw new IllegalArgumentException("плохой аргумент"); }
        @GetMapping("/unauth") void unauth() { throw new UnauthorizedException("нет токена"); }
        @GetMapping("/denied") void denied() { throw new AccessDeniedException("нет прав"); }
        @GetMapping("/state") void state() { throw new IllegalStateException("диск недоступен"); }
        @GetMapping("/big") void big() { throw new MaxUploadSizeExceededException(20L); }
        @GetMapping("/multipart") void multipart() { throw new MultipartException("битая граница"); }
        @GetMapping("/only-get") void onlyGet() { }
    }

    private MockMvc mvc;
    private GlobalExceptionHandler handler;
    private TextTemplate textTemplate;


    @BeforeEach
    void setUp() {
        StaticMessageSource ms = new StaticMessageSource();
        ms.addMessage("exception.request.data.invalid",   Locale.ENGLISH, "Некорректные данные запроса");
        ms.addMessage("exception.request.format.invalid", Locale.ENGLISH, "Неверный формат запроса");
        ms.addMessage("exception.file.read", Locale.ENGLISH, "Не удалось прочитать файл");   // ← добавлено

        LocaleContextHolder.setLocale(Locale.ENGLISH);

        textTemplate = new TextTemplate(ms);
        handler = new GlobalExceptionHandler(textTemplate);

        mvc = MockMvcBuilders.standaloneSetup(new Throwing())
                .setControllerAdvice(handler).build();
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    @DisplayName("invalidBody: первое field error возвращается как message")
    void invalidBodyReturnsFirstFieldErrorMessage() {
        FieldError first = new FieldError("req", "groupName", "Введите название группы");
        FieldError second = new FieldError("req", "participants", "Выберите участника");

        BindingResult result = mock(BindingResult.class);
        when(result.getFieldErrors()).thenReturn(List.of(first, second));

        MethodArgumentNotValidException ex = newException(result);

        ResponseEntity<Map<String, String>> resp = handler.invalidBody(ex);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).containsEntry("message", "Введите название группы");
    }

    @Test
    @DisplayName("invalidBody: нет field errors → fallback из TextTemplate")
    void invalidBodyFallsBackToTemplateWhenNoFieldErrors() {
        BindingResult result = mock(BindingResult.class);
        when(result.getFieldErrors()).thenReturn(List.of());

        MethodArgumentNotValidException ex = newException(result);

        ResponseEntity<Map<String, String>> resp = handler.invalidBody(ex);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).containsEntry("message", "Некорректные данные запроса");
    }

    @Test
    @DisplayName("invalidBody: field error с null message -> fallback в TextTemplate")
    void invalidBodyWithNullMessageFallsBackToTemplate() {
        FieldError nullMsg = new FieldError("req", "field", null);

        BindingResult result = mock(BindingResult.class);
        when(result.getFieldErrors()).thenReturn(List.of(nullMsg));

        ResponseEntity<Map<String, String>> resp =
                handler.invalidBody(newException(result));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody())
                .containsEntry("message", "Некорректные данные запроса");
    }

    @Test
    @DisplayName("unreadableBody: всегда 400 с сообщением о формате из TextTemplate")
    void unreadableBodyReturns400WithFormatMessage() {
        HttpMessageNotReadableException ex =
                new HttpMessageNotReadableException("broken json", (HttpInputMessage) null);

        ResponseEntity<Map<String, String>> resp = handler.unreadableBody(ex);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).containsEntry("message", "Неверный формат запроса");
    }

    @Test
    @DisplayName("unreadableBody: тело ответа — Map с единственным ключом message")
    void unreadableBodyBodyIsSingleKeyMap() {
        HttpMessageNotReadableException ex =
                new HttpMessageNotReadableException("x", (HttpInputMessage) null);

        ResponseEntity<Map<String, String>> resp = handler.unreadableBody(ex);

        assertThat(resp.getBody()).hasSize(1).containsOnlyKeys("message");
    }

    private static MethodArgumentNotValidException newException(BindingResult result) {
        try {
            Method dummy = GlobalExceptionHandlerTest.class
                    .getDeclaredMethod("dummyMethod", String.class);
            MethodParameter param = new MethodParameter(dummy, 0);
            return new MethodArgumentNotValidException(param, result);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("dummyMethod не найден", e);
        }
    }

    @SuppressWarnings("unused")
    private void dummyMethod(String arg) {
        // нужен только как MethodParameter для конструктора
    }

    @Test void badRequestIs400() throws Exception {
        mvc.perform(get("/t/bad")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("плохой аргумент"));
    }

    @Test void unauthorizedIs401() throws Exception {
        mvc.perform(get("/t/unauth")).andExpect(status().isUnauthorized());
    }

    @Test void deniedIs403() throws Exception {
        mvc.perform(get("/t/denied")).andExpect(status().isForbidden());
    }

    @Test void illegalStateIs500() throws Exception {
        mvc.perform(get("/t/state")).andExpect(status().isInternalServerError());
    }

    @Test void oversizedMultipartIs413() throws Exception {
        mvc.perform(get("/t/big")).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test void brokenMultipartIs400() throws Exception {
        mvc.perform(get("/t/multipart")).andExpect(status().isBadRequest());
    }

    @Test
    void unknownRouteStill404() throws Exception {
        mvc.perform(get("/api/v1/definitely-not-mapped").header("Authorization", "Bearer: "))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongMethodStill405() throws Exception {
        mvc.perform(post("/t/only-get")).andExpect(status().isMethodNotAllowed());
    }
}