package ru.otus.java.advanced.graduation.chatapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import ru.otus.java.advanced.graduation.chatcommon.config.TextConfig;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtProperties;
import ru.otus.java.advanced.graduation.chatcommon.security.JwtUtil;

/**
 * Точка входа в приложение чата API.
 *
 * <p>Запускает Spring Boot-контекст со встроенным веб-сервером и планировщиком задач.
 */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
@Import({JwtUtil.class, JwtProperties.class, TextConfig.class})
public class ChatApiApplication {

    /**
     * Запускает приложение.
     *
     * @param args аргументы командной строки, передаваемые в {@link SpringApplication#run(Class, String[])}
     */
    public static void main(String[] args) {
        SpringApplication.run(ChatApiApplication.class, args);
    }

}
