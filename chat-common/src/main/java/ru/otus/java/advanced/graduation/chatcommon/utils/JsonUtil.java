package ru.otus.java.advanced.graduation.chatcommon.utils;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.Getter;

import java.io.UncheckedIOException;

/**
 * Утилитарный класс для работы с Jackson {@link ObjectMapper}.
 *
 * <p>Содержит общий настроенный экземпляр сериализатора/десериализатора,
 * чтобы не создавать {@link ObjectMapper} многократно.</p>
 */

@Getter
public final class JsonUtil {

    /**
     * Общий экземпляр {@link ObjectMapper}.
     *
     * <p>Настройки:</p>
     * <ul>
     *     <li>не падать при неизвестных свойствах;</li>
     *     <li>включить красивый вывод JSON;</li>
     *     <li>поддержать работу с типами даты/времени из Java Time API.</li>
     * </ul>
     */

    public static final ObjectMapper MAPPER = new ObjectMapper();

    static {
        MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        MAPPER.enable(SerializationFeature.INDENT_OUTPUT);
        MAPPER.registerModule(new JavaTimeModule());
    }

    private JsonUtil() {
    }

    /**
     * Сериализует объект в строку JSON.
     *
     * @param object объект для сериализации
     * @return JSON-представление объекта
     * @throws UncheckedIOException если произошла ошибка при сериализации
     */
    public static String toJson(Object object) {
        try {
            return MAPPER.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Десериализует объект из JSON.
     *
     * @param json  JSON-представление объекта
     * @param clazz тип объекта для десериализации
     * @return десериализованный класс
     * @throws UncheckedIOException если произошла ошибка при десериализации
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        try {
            return MAPPER.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }
}
