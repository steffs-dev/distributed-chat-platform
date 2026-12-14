package ru.otus.java.advanced.graduation.chatcommon.utils;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.*;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.event.SessionTermination;

import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

public class JsonUtilTest {
    @Test
    @DisplayName("Round-trip DTO через Kafka-сериализатор не теряет поля")
    void roundTrip() throws Exception {
        MessageDto dto = MessageDto.builder()
                .id("m-1").conversationId("c-1").senderId("u-1")
                .senderNickname("Boss").content("привет")
                .createdAt(LocalDateTime.of(2026, 11, 28, 17, 0))
                .type("TEXT").build();

        String json = JsonUtil.toJson(dto);
        MessageDto back = JsonUtil.fromJson(json, MessageDto.class);

        assertThat(back).isEqualTo(dto);
    }

    @Test
    @DisplayName("Неизвестные поля не роняют десериализацию (обратная совместимость событий)")
    void unknownPropertiesIgnored() throws Exception {
        String json = """
                {"id":"m-1","conversationId":"c-1","senderId":"u-1",
                 "content":"x","type":"TEXT","someFutureField":42}
                """;
        assertThat(JsonUtil.fromJson(json, MessageDto.class).id()).isEqualTo("m-1");
    }

    @Test
    @DisplayName("ВНИМАНИЕ: JsonUtil пишет даты массивом — фронт обязан это понимать")
    void datesAreArrays() {
        String json = JsonUtil.toJson(MessageDto.builder()
                .createdAt(LocalDateTime.of(2026, 11, 28, 17, 0)).build());

        assertThat(json).contains("[ 2026, 11, 28, 17, 0 ]");
    }

    @Test
    @DisplayName("toJson выдаёт pretty-printed JSON (INDENT_OUTPUT включён)")
    void prettyPrints() {
        String json = JsonUtil.toJson(Map.of("id", "u-1", "reason", "ban"));
        assertThat(json).contains("\n");   // pretty-print добавляет переводы строк
    }

    @Test
    @DisplayName("MAPPER игнорирует неизвестные поля (FAIL_ON_UNKNOWN_PROPERTIES=false)")
    void ignoresUnknownFields() throws JsonProcessingException {
        String json = """
                {
                  "userId": "u-1",
                  "unknownField": "ignored"
                }
                """;

        SessionTermination parsed = JsonUtil.fromJson(json, SessionTermination.class);

        assertThat(parsed.userId()).isEqualTo("u-1");
    }

    @Test
    @DisplayName("toJson оборачивает JsonProcessingException в UncheckedIOException (циклическая ссылка)")
    void wrapsJsonProcessingException() {
        CyclicNode node = new CyclicNode();
        node.self = node;

        assertThatThrownBy(() -> JsonUtil.toJson(node))
                .isInstanceOf(UncheckedIOException.class)
                .hasCauseInstanceOf(JsonProcessingException.class);
    }

    @Test
    @DisplayName("MAPPER.readValue десериализует валидный JSON в объект")
    void parsesValidJson() throws JsonProcessingException {
        String json = """
                {
                  "userId": "u-1",
                  "reason": "ban",
                  "type": "BAN"
                }
                """;

        SessionTermination parsed = JsonUtil.fromJson(json, SessionTermination.class);

        assertThat(parsed).isNotNull();
        assertThat(parsed.userId()).isEqualTo("u-1");
        assertThat(parsed.reason()).isEqualTo("ban");
        assertThat(parsed.type()).isEqualTo("BAN");
    }

    @Test
    @DisplayName("fromJSON бросает UncheckedIOException на некорректном JSON")
    void throwsOnMalformedJson() {
        assertThatThrownBy(() -> JsonUtil.fromJson("{not valid json", SessionTermination.class))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    @DisplayName("Round-trip SessionTermination через JsonUtil сохраняет все поля")
    void roundTripPreservesFields() throws JsonProcessingException {
        SessionTermination original = SessionTermination.builder()
                .userId("u-42")
                .reason("account.deactivated")
                .type("BAN")
                .build();

        String json = JsonUtil.toJson(original);
        SessionTermination restored = JsonUtil.fromJson(json, SessionTermination.class);

        assertThat(restored.userId()).isEqualTo(original.userId());
        assertThat(restored.reason()).isEqualTo(original.reason());
        assertThat(restored.type()).isEqualTo(original.type());
    }

    static class CyclicNode {
        public CyclicNode self;
    }
}
