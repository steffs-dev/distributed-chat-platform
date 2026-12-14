package ru.otus.java.advanced.graduation.chatcommon.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextTemplateTest {

    static final String RESET       = "\033[0m";
    static final String RED_BOLD    = "\033[1;31m";
    static final String GREEN_BOLD  = "\033[1;32m";
    static final String YELLOW_BOLD = "\033[1;33m";
    static final String BLUE_BOLD   = "\033[1;34m";

    StaticMessageSource messageSource;
    TextTemplate textTemplate;

    @BeforeEach
    void setUp() {
        messageSource = new StaticMessageSource();
        messageSource.addMessage("greeting", Locale.ENGLISH, "Hello");
        messageSource.addMessage("account.deactivated", Locale.ENGLISH, "Account deactivated");
        messageSource.addMessage("exception.login.length", Locale.ENGLISH,
                "Login must be between {0} and {1} characters");
        messageSource.addMessage("log.key", Locale.ENGLISH, "some message");

        LocaleContextHolder.setLocale(Locale.ENGLISH);
        textTemplate = new TextTemplate(messageSource);
    }

    @AfterEach
    void tearDown() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    @DisplayName("getSimpleText возвращает локализованное сообщение по ключу")
    void returnsMessage() {
        assertThat(textTemplate.getSimpleText("greeting")).isEqualTo("Hello");
    }

    @Test
    @DisplayName("getSimpleText возвращает сам ключ как fallback, если ключ не найден")
    void returnsKeyAsFallback() {
        assertThat(textTemplate.getSimpleText("missing.key")).isEqualTo("missing.key");
    }

    @Test
    @DisplayName("format возвращает локализованное сообщение по ключу")
    void formatReturnsMessage() {
        assertThat(textTemplate.format("greeting")).isEqualTo("Hello");
    }

    @Test
    @DisplayName("format возвращает сам ключ как fallback, если ключ не найден")
    void formatReturnsKeyAsFallback() {
        assertThat(textTemplate.format("missing.key")).isEqualTo("missing.key");
    }

    @Test
    @DisplayName("format подставляет аргументы в плейсхолдеры {0}, {1}")
    void substitutesPlaceholders() {
        String result = textTemplate.format("exception.login.length", 3, 20);
        assertThat(result).isEqualTo("Login must be between 3 and 20 characters");
    }

    @Test
    @DisplayName("format не падает при null-массиве аргументов")
    void handlesNullArgs() {
        assertThat(textTemplate.format("greeting", (Object[]) null)).isEqualTo("Hello");
    }

    @Test
    @DisplayName("format возвращает ключ как fallback даже при наличии аргументов")
    void unknownKeyWithArgsReturnsKey() {
        assertThat(textTemplate.format("missing.key", 1, 2, 3)).isEqualTo("missing.key");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @EnumSource(TextTemplate.LogType.class)
    @DisplayName("getClassifiedText окрашивает сообщение в цвет, соответствующий LogType")
    void usesCorrectColorForAllTypes(TextTemplate.LogType type) {
        String result = textTemplate.getClassifiedText(TextTemplateTest.class, "log.key", type);

        String expectedColor = switch (type) {
            case DEBUG -> YELLOW_BOLD;
            case INFO  -> GREEN_BOLD;
            case WARN  -> BLUE_BOLD;
            case ERROR -> RED_BOLD;
        };

        assertThat(result)
                .startsWith(expectedColor)
                .contains("[TEXTTEMPLATETEST]:")
                .contains(RESET)
                .endsWith("some message");
    }

    @Test
    @DisplayName("getClassifiedText пишет имя класса в верхнем регистре в квадратных скобках")
    void uppercasesClassName() {
        String result = textTemplate.getClassifiedText(String.class, "log.key", TextTemplate.LogType.INFO);
        assertThat(result).contains("[STRING]:");
    }

    @Test
    @DisplayName("getClassifiedText подставляет аргументы в тело сообщения")
    void substitutesPlaceholdersInBody() {
        String result = textTemplate.getClassifiedText(
                TextTemplateTest.class, "exception.login.length", TextTemplate.LogType.ERROR, 3, 20);

        assertThat(result)
                .contains("[TEXTTEMPLATETEST]:")
                .contains("Login must be between 3 and 20 characters");
    }

    @Test
    @DisplayName("getClassifiedText ставит escape-последовательность RESET после имени класса")
    void resetSequenceAfterClassName() {
        String result = textTemplate.getClassifiedText(
                TextTemplateTest.class, "log.key", TextTemplate.LogType.WARN);

        int classIdx = result.indexOf("[TEXTTEMPLATETEST]:");
        int resetIdx = result.indexOf(RESET);
        assertThat(classIdx).isGreaterThanOrEqualTo(0);
        assertThat(resetIdx).isGreaterThan(classIdx);
    }

    @Test
    @DisplayName("getClassifiedText бросает NPE при null-классе")
    void throwsNpeForNullClass() {
        assertThatThrownBy(() -> textTemplate.getClassifiedText(
                null, "log.key", TextTemplate.LogType.INFO))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("getClassifiedText бросает NPE при null-типе")
    void throwsNpeForNullType() {
        assertThatThrownBy(() -> textTemplate.getClassifiedText(
                TextTemplateTest.class, "log.key", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("LogType содержит ровно 4 значения в порядке DEBUG, INFO, WARN, ERROR")
    void hasFourValuesInOrder() {
        assertThat(TextTemplate.LogType.values()).containsExactly(
                TextTemplate.LogType.DEBUG,
                TextTemplate.LogType.INFO,
                TextTemplate.LogType.WARN,
                TextTemplate.LogType.ERROR);
    }

    @Test
    @DisplayName("LogType.valueOf работает для всех четырёх имён")
    void valueOfWorksForAllNames() {
        assertThat(TextTemplate.LogType.valueOf("DEBUG")).isEqualTo(TextTemplate.LogType.DEBUG);
        assertThat(TextTemplate.LogType.valueOf("INFO")).isEqualTo(TextTemplate.LogType.INFO);
        assertThat(TextTemplate.LogType.valueOf("WARN")).isEqualTo(TextTemplate.LogType.WARN);
        assertThat(TextTemplate.LogType.valueOf("ERROR")).isEqualTo(TextTemplate.LogType.ERROR);
    }
}