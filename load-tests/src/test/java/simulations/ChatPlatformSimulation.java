package simulations;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;

import java.time.Duration;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class ChatPlatformSimulation extends Simulation {

    HttpProtocolBuilder httpProtocol = http
            .baseUrl("http://localhost:8081")
            .acceptHeader("application/json")
            .contentTypeHeader("application/json");

    ScenarioBuilder restUser = scenario("REST user")
            .feed(csv("users.csv").circular())
            .exec(http("POST /auth/login")
                    .post("/api/v1/auth/login")
                    .body(StringBody("{\"login\":\"#{login}\",\"password\":\"#{password}\"}"))
                    .check(status().is(200))
                    .check(jsonPath("$.token").saveAs("jwt"))
            )
            .pause(Duration.ofSeconds(1))
            .exec(http("GET /conversations")
                    .get("/api/v1/conversations")
                    .header("Authorization", "Bearer #{jwt}")
                    .check(status().is(200))
            )
            .pause(Duration.ofSeconds(1))
            .exec(http("GET /conversations/conv-1/messages")
                    .get("/api/v1/conversations/conv-1/messages?limit=50")
                    .header("Authorization", "Bearer #{jwt}")
                    .check(status().is(200))
            );

    {
        setUp(
                restUser.injectOpen(
                        rampUsersPerSec(5).to(50).during(Duration.ofSeconds(30)),
                        constantUsersPerSec(50).during(Duration.ofMinutes(1))
                )
        ).protocols(httpProtocol)
                .assertions(
                        global().successfulRequests().percent().gt(99.0),
                        global().responseTime().percentile3().lt(800),
                        global().responseTime().percentile4().lt(2000)
                );
    }
}