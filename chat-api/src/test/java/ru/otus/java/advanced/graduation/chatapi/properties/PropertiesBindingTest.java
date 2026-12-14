package ru.otus.java.advanced.graduation.chatapi.properties;

import org.junit.jupiter.api.*;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;

import static org.assertj.core.api.Assertions.*;

public class PropertiesBindingTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ConfigurationPropertiesAutoConfiguration.class,
                    ValidationAutoConfiguration.class))
            .withUserConfiguration(Enable.class);

    @Configuration
    @EnableConfigurationProperties({AttachmentsProperties.class, ValidationProperties.class})
    static class Enable {}

    @Test
    void attachmentDefaults() {
        runner.run(ctx -> assertThat(ctx.getBean(AttachmentsProperties.class))
                .satisfies(p -> {
                    assertThat(p.maxSize()).isEqualTo(DataSize.ofMegabytes(20));
                    assertThat(p.thumbWidth()).isEqualTo(264);
                    assertThat(p.isImage("image/png")).isTrue();
                    assertThat(p.isImage("IMAGE/PNG")).isTrue();
                    assertThat(p.isAllowed("application/x-msdownload")).isFalse();
                    assertThat(p.tempPath().getParent()).isEqualTo(p.rootPath().getParent());
                }));
    }

    @Test
    @DisplayName("thumb-width ниже минимума → контекст не поднимается")
    void thumbWidthTooSmall() {
        runner.withPropertyValues("chat.attachments.thumb-width=8")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    @DisplayName("login-min больше login-max → отказ на старте")
    void inconsistentBounds() {
        runner.withPropertyValues("chat.validation.login-min=30", "chat.validation.login-max=20")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    @DisplayName("Политику длины можно ослабить конфигом")
    void relaxedPolicy() {
        runner.withPropertyValues("chat.validation.login-min=1", "chat.validation.password-min=1")
                .run(ctx -> assertThat(ctx.getBean(ValidationProperties.class).loginMin()).isEqualTo(1));
    }
}
