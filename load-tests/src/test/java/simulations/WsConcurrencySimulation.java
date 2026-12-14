package simulations;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import java.time.Duration;
import java.util.UUID;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class WsConcurrencySimulation extends Simulation {

    // 1. Настройка HTTP-протокола (для логина, чтобы получить JWT)
    HttpProtocolBuilder httpProtocol = http
            .baseUrl("http://localhost:8081")
            .acceptHeader("application/json")
            .contentTypeHeader("application/json");

    // 2. Фидер с пользователями (users.csv из предыдущих тестов)
    FeederBuilder<String> users = csv("users.csv").circular();

    // 3. Шаг логина (получаем токен)
    ChainBuilder login = exec(
            http("POST /auth/login")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"#{login}\",\"password\":\"#{password}\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
    );

    // 4. Шаг отправки сообщений по WebSocket
    ChainBuilder sendMessages = repeat(30, "i").on(
            pause(Duration.ofSeconds(1))
                    // Генерируем уникальный UUID для каждого сообщения
                    .exec(session -> session.set("msgId", UUID.randomUUID().toString()))
                    .exec(
                            ws("WS Send Message")
                                    // Отправляем JSON на шлюз (порт 8082)
                                    .sendText("{\"messageId\":\"#{msgId}\",\"conversationId\":\"conv-1\",\"content\":\"load test #{i}\"}")
                    )
    );

    // 5. Сценарий
    ScenarioBuilder wsScenario = scenario("WS sender")
            .feed(users)
            .exec(login)
            .pause(1)
            .exec(
                    ws("WS Connect")
                            // Подключаемся к Gateway (порт 8082), передаем JWT в query-параметре
                            .connect("ws://localhost:8082/ws/chat?token=#{jwt}")
            )
            .pause(Duration.ofSeconds(2)) // Ждем 2 секунды, чтобы Handshake завершился
            .exec(sendMessages)
            .exec(ws("WS Close").close());

    // 6. Нагрузка
    {
        setUp(
                wsScenario.injectOpen(
                        // Запускаем 200 одновременных WebSocket-сессий с разгоном за 10 секунд
                        rampUsers(2000).during(Duration.ofSeconds(20))
                )
        ).protocols(httpProtocol)
                .assertions(
                        // Проверяем, что 95% запросов (логинов и WS-соединений) успешны
                        global().successfulRequests().percent().gt(95.0)
                );
    }
}