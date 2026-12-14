package simulations;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import java.time.Duration;
import java.util.UUID;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class WsOutboundSimulation extends Simulation {

    // Статическая переменная для хранения ID созданного чата
    private static String chatId;

    // Настройка HTTP для логина
    HttpProtocolBuilder httpProtocol = http
            .baseUrl("http://localhost:8081")
            .acceptHeader("application/json")
            .contentTypeHeader("application/json");

    // ==========================================
    // СЦЕНАРИЙ 1: СЛУШАТЕЛЬ (loaduser1)
    // ==========================================
    ScenarioBuilder receiver = scenario("WS Receiver (loaduser1)")
            .exec(http("Login Receiver")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"loaduser1\",\"password\":\"Passw0rd1\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
            )
            .pause(1)
            .exec(
                    ws("WS Connect Receiver")
                            .connect("ws://localhost:8082/ws/chat?token=#{jwt}")
            )
            .pause(Duration.ofSeconds(10))
            .exec(ws("WS Close Receiver").close());

    // ==========================================
    // СЦЕНАРИЙ 2: ОТПРАВИТЕЛЬ (Boss)
    // ==========================================
    ScenarioBuilder sender = scenario("WS Sender (Boss)")
            .exec(http("Login Sender")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"Boss\",\"password\":\"pass\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
            )
            .pause(2)
            .exec(
                    ws("WS Connect Sender")
                            .connect("ws://localhost:8082/ws/chat?token=#{jwt}")
            )
            .pause(1)
            .exec(session -> session.set("msgId", UUID.randomUUID().toString()))
            .exec(
                    ws("WS Send Message")
                            .sendText(session ->
                                    "{\"messageId\":\"" + session.getString("msgId") +
                                            "\",\"conversationId\":\"" + chatId +
                                            "\",\"content\":\"Outbound test message\"}"
                            )
            )
            .pause(Duration.ofSeconds(5))
            .exec(ws("WS Close Sender").close());

    // ==========================================
    // Блок инициализации: сначала настраиваем чат, затем запускаем тест
    // ==========================================
    {
        try {
            chatId = createChat();
            System.out.println("Тестовый чат создан: " + chatId);
        } catch (Exception e) {
            throw new RuntimeException("Не удалось подготовить тестовые данные", e);
        }

        setUp(
                receiver.injectOpen(atOnceUsers(1)),
                sender.injectOpen(atOnceUsers(1))
        ).protocols(httpProtocol)
                .assertions(
                        global().successfulRequests().percent().gt(95.0)
                );
    }

    // ==========================================
    // Статический метод создания чата (вызывается в блоке инициализации)
    // ==========================================
    private static String createChat() throws Exception {
        HttpClient client = HttpClient.newHttpClient();

        // 1. Логинимся под Boss, чтобы получить токен
        HttpRequest loginReqBoss = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8081/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"login\":\"Boss\",\"password\":\"pass\"}"))
                .build();
        HttpResponse<String> loginResBoss = client.send(loginReqBoss, HttpResponse.BodyHandlers.ofString());

        Matcher tokenMatcher = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(loginResBoss.body());
        String bossToken = tokenMatcher.find() ? tokenMatcher.group(1) : "";
        if (bossToken.isEmpty()) {
            throw new RuntimeException("Не удалось получить токен Boss. Ответ: " + loginResBoss.body());
        }

        // 2. Логинимся под loaduser1, чтобы получить его UUID (userId)
        HttpRequest loginReqUser = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8081/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"login\":\"loaduser1\",\"password\":\"Passw0rd1\"}"))
                .build();
        HttpResponse<String> loginResUser = client.send(loginReqUser, HttpResponse.BodyHandlers.ofString());

        Matcher userIdMatcher = Pattern.compile("\"userId\":\"([^\"]+)\"").matcher(loginResUser.body());
        String loaduser1Id = userIdMatcher.find() ? userIdMatcher.group(1) : "";
        if (loaduser1Id.isEmpty()) {
            throw new RuntimeException("Не удалось получить ID loaduser1. Ответ: " + loginResUser.body());
        }

        // 3. Создаем приватный чат, передавая правильный UUID
        HttpRequest chatReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8081/api/v1/conversations/private"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bossToken)
                .POST(HttpRequest.BodyPublishers.ofString("{\"targetUserId\":\"" + loaduser1Id + "\"}"))
                .build();
        HttpResponse<String> chatRes = client.send(chatReq, HttpResponse.BodyHandlers.ofString());

        Matcher chatIdMatcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(chatRes.body());
        String id = chatIdMatcher.find() ? chatIdMatcher.group(1) : "";
        if (id.isEmpty()) {
            throw new RuntimeException("Не удалось создать чат. Ответ: " + chatRes.body());
        }
        return id;
    }
}