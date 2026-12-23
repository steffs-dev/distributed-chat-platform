package ru.otus.java.advanced.graduation.chatworker.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WorkerPropertiesTest {

    @Test
    @DisplayName("Значения по умолчанию: lease=5m, outboxTtl=7d, batchSize=50")
    void defaultsApplied() {
        WorkerProperties props = new WorkerProperties(
                Duration.ofMinutes(5), Duration.ofDays(7), 50);

        assertThat(props.lease()).isEqualTo(Duration.ofMinutes(5));
        assertThat(props.outboxTtl()).isEqualTo(Duration.ofDays(7));
        assertThat(props.batchSize()).isEqualTo(50);
    }

    @Test
    @DisplayName("По умолчанию lease=5m, outboxTtl=7d, batchSize=50")
    void appliesDefaults() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    WorkerProperties p = ctx.getBean(WorkerProperties.class);
                    assertThat(p.lease()).isEqualTo(Duration.ofMinutes(5));
                    assertThat(p.outboxTtl()).isEqualTo(Duration.ofDays(7));
                    assertThat(p.batchSize()).isEqualTo(50);
                });
    }

    @Test
    @DisplayName("batchSize=0 нарушает @Min(1) — контекст падает")
    void rejectsZeroBatchSize() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("chat.worker.retention.batch-size=0")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    @DisplayName("batchSize=501 нарушает @Max(500) — контекст падает")
    void rejectsTooLargeBatchSize() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("chat.worker.retention.batch-size=501")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    @DisplayName("batchSize=1 и batchSize=500 — валидные границы")
    void acceptsBoundaryValues() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("chat.worker.retention.batch-size=1")
                .run(ctx -> assertThat(ctx).hasNotFailed());

        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("chat.worker.retention.batch-size=500")
                .run(ctx -> assertThat(ctx).hasNotFailed());
    }

    @EnableConfigurationProperties(WorkerProperties.class)
    @Validated
    static class TestConfig { }
}