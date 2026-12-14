package ru.otus.java.advanced.graduation.chatapi.support;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.ConfluentKafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

public abstract class AbstractContainerTest {

    @Autowired
    JdbcTemplate jdbcTemplate;

    protected static final PostgreSQLContainer<?> PG =
            new PostgreSQLContainer<>("postgres:16-alpine");

    protected static final ConfluentKafkaContainer KAFKA =
            new ConfluentKafkaContainer(DockerImageName.parse(
                    "confluentinc/cp-kafka:7.6.1"))
                    .withEnv("KAFKA_AUTO_CREATE_TOPICS_ENABLE", "true");

    @SuppressWarnings("resource")
    protected static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final boolean DOCKER_READY;

    static {
        boolean ok = false;
        try {
            PG.start();
            KAFKA.start();
            REDIS.start();
            ok = true;
        } catch (Throwable t) {
            System.err.println("[TESTS] Docker недоступен, интеграционные тесты пропущены: "
                    + t.getMessage());
        }
        DOCKER_READY = ok;
    }

    @BeforeAll
    static void requireDocker() {
        Assumptions.assumeTrue(DOCKER_READY, "Docker недоступен");
    }

    @BeforeEach
    void cleanSharedState() {
        jdbcTemplate.execute("TRUNCATE TABLE outbox_events");
        jdbcTemplate.execute("TRUNCATE TABLE event_publication");
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", PG::getJdbcUrl);
        r.add("spring.datasource.username", PG::getUsername);
        r.add("spring.datasource.password", PG::getPassword);
        r.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        r.add("spring.kafka.consumer.group-id", () -> "test-" + UUID.randomUUID());
        r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        r.add("chat.security.jwt.secret", () -> "test-secret-key-at-least-32-bytes-long-123456");
        r.add("chat.attachments.root", () -> System.getProperty("java.io.tmpdir") + "/chat-test-att");
    }
}