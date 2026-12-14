package simulations;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import java.time.Duration;
import java.util.UUID;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class WsOutboundLoadSimulation extends Simulation {

    private static String chatId;
    private static final int USERS_COUNT = 100;
    private static final int MESSAGES_COUNT = 100;

    HttpProtocolBuilder httpProtocol = http
            .baseUrl("http://localhost:8081")
            .acceptHeader("application/json")
            .contentTypeHeader("application/json");

    // Слушатели: подключаются, ждут первое сообщение (с таймаутом 15 сек), закрываются
    ScenarioBuilder receivers = scenario("WS Receivers")
            .feed(csv("users.csv").circular())
            .exec(http("Login Receiver")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"#{login}\",\"password\":\"#{password}\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
            )
            .exec(
                    ws("Connect Receiver")
                            .connect("ws://localhost:8082/ws/chat?token=#{jwt}")
                            // ✅ await(30).on(...) — правильный синтаксис
                            .await(30).on(
                                    ws.checkTextMessage("Outbound received")
                                            .check(regex("Outbound test message"))
                            )
            )
            .pause(Duration.ofSeconds(5))
            .exec(ws("Close Receiver").close());

    // Отправитель: 100 сообщений по 50 мс
    ScenarioBuilder sender = scenario("WS Sender (Boss)")
            .exec(http("Login Sender")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"Boss\",\"password\":\"pass\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
            )
            .pause(2)
            .exec(
                    ws("Connect Sender")
                            .connect("ws://localhost:8082/ws/chat?token=#{jwt}")
            )
            .pause(1)
            .repeat(MESSAGES_COUNT, "m").on(
                    pause(Duration.ofMillis(50))
                            .exec(session -> session.set("msgId", UUID.randomUUID().toString()))
                            .exec(
                                    ws("Send Message")
                                            .sendText(session ->
                                                    "{\"messageId\":\"" + session.getString("msgId") +
                                                            "\",\"conversationId\":\"" + chatId +
                                                            "\",\"content\":\"Outbound test message #{m}\"}"
                                            )
                            )
            )
            .pause(Duration.ofSeconds(10))
            .exec(ws("Close Sender").close());

    {
        try {
            chatId = setupGroupChat();
            System.out.println("Групповой чат на " + USERS_COUNT + " человек создан: " + chatId);
        } catch (Exception e) {
            throw new RuntimeException("Ошибка при подготовке данных", e);
        }

        setUp(
                // Плавно подключаем 100 слушателей за 10 секунд
                receivers.injectOpen(rampUsers(USERS_COUNT).during(Duration.ofSeconds(10))),
                // Boss подключается через 3 секунды после старта (atOnceUsers вместо atLeastOnceUsers)
                sender.injectOpen(atOnceUsers(1))
        ).protocols(httpProtocol)
                .assertions(
                        global().successfulRequests().percent().gt(95.0)
                );
    }

    private static String setupGroupChat() throws Exception {
        HttpClient client = HttpClient.newHttpClient();

        HttpRequest loginReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8081/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"login\":\"Boss\",\"password\":\"pass\"}"))
                .build();
        HttpResponse<String> loginRes = client.send(loginReq, HttpResponse.BodyHandlers.ofString());
        Matcher tokenMatcher = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(loginRes.body());
        String bossToken = tokenMatcher.find() ? tokenMatcher.group(1) : "";

        List<String> userIds = new ArrayList<>();
        for (int i = 1; i <= USERS_COUNT; i++) {
            HttpRequest userLoginReq = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:8081/api/v1/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"login\":\"loaduser" + i + "\",\"password\":\"Passw0rd" + i + "\"}"))
                    .build();
            HttpResponse<String> userLoginRes = client.send(userLoginReq, HttpResponse.BodyHandlers.ofString());
            Matcher idMatcher = Pattern.compile("\"userId\":\"([^\"]+)\"").matcher(userLoginRes.body());
            if (idMatcher.find()) {
                userIds.add("\"" + idMatcher.group(1) + "\"");
            } else {
                throw new RuntimeException("Не найден loaduser" + i);
            }
        }

        String participantsJson = String.join(",", userIds);
        String chatBody = "{\"groupName\":\"Load Test Group\",\"participantIds\":[" + participantsJson + "]}";

        HttpRequest chatReq = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8081/api/v1/conversations/group"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bossToken)
                .POST(HttpRequest.BodyPublishers.ofString(chatBody))
                .build();
        HttpResponse<String> chatRes = client.send(chatReq, HttpResponse.BodyHandlers.ofString());

        Matcher chatIdMatcher = Pattern.compile("\"id\":\"([^\"]+)\"").matcher(chatRes.body());
        if (chatIdMatcher.find()) {
            return chatIdMatcher.group(1);
        } else {
            throw new RuntimeException("Не удалось создать чат: " + chatRes.body());
        }
    }
}