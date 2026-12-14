package ru.otus.java.advanced.graduation.chate2e;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.Tag;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@Tag("e2e")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ChatEndToEndTest {

    private static final String API = "http://localhost:8081/api/v1";
    private static final String WS = "ws://localhost:8082/ws/chat";
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private record Session(String userId, String token, String nickname) {}

    private static Session alice, bob;
    private static String conversationId;

    private static JsonNode post(String path, String body, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(API + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) b.header("Authorization", "Bearer " + token);
        HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(r.statusCode()).isBetween(200, 299);
        return JSON.readTree(r.body());
    }

    private static Session register(String login) throws Exception {
        JsonNode n = post("/auth/register",
                "{\"login\":\"%s\",\"password\":\"pass\"}".formatted(login), null);
        return new Session(n.get("userId").asText(), n.get("token").asText(), login);
    }

    /** Простой WS-клиент, складывающий входящие тексты в очередь. */
    private static final class WsClient implements WebSocket.Listener {
        final BlockingQueue<String> inbox = new LinkedBlockingQueue<>();
        final StringBuilder buffer = new StringBuilder();
        WebSocket socket;

        void connect(String token) throws Exception {
            socket = HttpClient.newHttpClient().newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create(WS + "?token=" + token), this)
                    .get(5, TimeUnit.SECONDS);
        }

        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) { inbox.add(buffer.toString()); buffer.setLength(0); }
            ws.request(1);
            return null;
        }

        void send(String json) { socket.sendText(json, true); }

        String await(String needle, int seconds) throws Exception {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (System.nanoTime() < deadline) {
                String msg = inbox.poll(200, TimeUnit.MILLISECONDS);
                if (msg != null && msg.contains(needle)) return msg;
            }
            throw new AssertionError("Не дождались сообщения с '" + needle + "'");
        }

        void close() { socket.sendClose(WebSocket.NORMAL_CLOSURE, "bye"); }
    }

    @Test @Order(1)
    void registerUsersAndCreateChat() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        alice = register("alice" + suffix);
        bob = register("bob" + suffix);

        JsonNode chat = post("/conversations/private",
                "{\"targetUserId\":\"%s\"}".formatted(bob.userId()), alice.token());
        conversationId = chat.get("id").asText();

        assertThat(conversationId).isNotBlank();
    }

    @Test @Order(2)
    void messageTravelsThroughWholePipeline() throws Exception {
        WsClient bobWs = new WsClient();
        bobWs.connect(bob.token());
        WsClient aliceWs = new WsClient();
        aliceWs.connect(alice.token());

        String messageId = UUID.randomUUID().toString();
        aliceWs.send("""
                {"messageId":"%s","conversationId":"%s","content":"сквозной тест"}
                """.formatted(messageId, conversationId));

        // gateway → Kafka → api → outbox → worker → Kafka → gateway → WS
        String received = bobWs.await(messageId, 20);
        assertThat(received).contains("сквозной тест");

        aliceWs.close();
        bobWs.close();
    }

    @Test @Order(3)
    void deletePropagatesToRecipient() throws Exception {
        WsClient bobWs = new WsClient();
        bobWs.connect(bob.token());
        WsClient aliceWs = new WsClient();
        aliceWs.connect(alice.token());

        String messageId = UUID.randomUUID().toString();
        aliceWs.send("""
                {"messageId":"%s","conversationId":"%s","content":"под удаление"}
                """.formatted(messageId, conversationId));
        bobWs.await(messageId, 20);

        HttpRequest delete = HttpRequest.newBuilder(URI.create(API + "/messages/" + messageId))
                .header("Authorization", "Bearer " + alice.token())
                .DELETE().build();
        assertThat(HTTP.send(delete, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(204);

        assertThat(bobWs.await("MESSAGE_DELETED", 20)).contains(messageId);

        aliceWs.close();
        bobWs.close();
    }

    @Test @Order(4)
    void historyIsNotReadableByStranger() throws Exception {
        Session stranger = register("eve" + UUID.randomUUID().toString().substring(0, 8));

        HttpRequest req = HttpRequest.newBuilder(
                        URI.create(API + "/conversations/" + conversationId + "/messages"))
                .header("Authorization", "Bearer " + stranger.token()).GET().build();

        assertThat(HTTP.send(req, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(403);
    }
}