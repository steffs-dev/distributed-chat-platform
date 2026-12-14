package ru.otus.java.advanced.graduation.chatcommon.utils;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * Шаблон для форматирования и окрашивания лог-сообщений.
 *
 * <p>Использует {@link MessageSource} для локализованного получения текста по ключу
 * и ANSI-последовательности для раскраски вывода в консоль в зависимости от уровня логирования.</p>
 */
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public final class TextTemplate {

    MessageSource messageSource;

    /**
     * Сброс цвета текста (Text Reset).
     */
    static String RESET = "\033[0m";

    /**
     * Жирный красный цвет.
     */
    static String RED_BOLD = "\033[1;31m";

    /**
     * Жирный зелёный цвет.
     */
    static String GREEN_BOLD = "\033[1;32m";

    /**
     * Жирный жёлтый цвет.
     */
    static String YELLOW_BOLD = "\033[1;33m";

    /**
     * Жирный синий цвет.
     */
    static String BLUE_BOLD = "\033[1;34m";

    /**
     * Уровень логирования, определяющий цвет вывода.
     */
    public enum LogType {
        /**
         * Уровень отладки.
         */
        DEBUG("DEBUG"),
        /**
         * Информационное сообщение.
         */
        INFO("INFO"),
        /**
         * Предупреждение.
         */
        WARN("WARN"),
        /**
         * Ошибка.
         */
        ERROR("ERROR");

        final String type;

        LogType(String type) {
            this.type = type;
        }
    }

    /**
     * Возвращает локализованный текст по ключу без дополнительного оформления.
     *
     * @param key ключ сообщения в resource bundle
     * @return локализованный текст или сам ключ, если сообщение не найдено
     */
    public String getSimpleText(String key) {
        return messageSource.getMessage(key, null, key, LocaleContextHolder.getLocale());
    }

    /**
     * Форматирует сообщение по ключу и окрашивает его в цвет в зависимости от уровня логирования.
     *
     * @param clazz класс-источник сообщения (используется в префиксе)
     * @param key   ключ сообщения в resource bundle
     * @param type  уровень логирования, определяющий цвет
     * @param args  аргументы для подстановки в шаблон сообщения
     * @return отформатированная и окрашенная строка
     */
    public String getClassifiedText(Class<?> clazz, String key, LogType type, Object... args) {
        String text = format(key, args);

        return color(type) + "[" + clazz.getSimpleName().toUpperCase() + "]:" + RESET + " " + text;
    }

    /**
     * Форматирует сообщение по ключу с подстановкой аргументов.
     *
     * @param key  ключ сообщения в resource bundle
     * @param args аргументы для подстановки в шаблон сообщения
     * @return отформатированный локализованный текст
     */
    public String format(String key, Object... args) {
        return messageSource.getMessage(key, args, key, LocaleContextHolder.getLocale());
    }

    /**
     * Возвращает ANSI-последовательность цвета для заданного уровня логирования.
     *
     * @param type уровень логирования
     * @return ANSI-код цвета
     */
    private static String color(LogType type) {
        return switch (type) {
            case DEBUG -> YELLOW_BOLD;
            case INFO -> GREEN_BOLD;
            case WARN -> BLUE_BOLD;
            case ERROR -> RED_BOLD;
        };
    }
}
