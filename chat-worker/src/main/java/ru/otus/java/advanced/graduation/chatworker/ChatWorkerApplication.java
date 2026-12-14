package ru.otus.java.advanced.graduation.chatworker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import ru.otus.java.advanced.graduation.chatcommon.config.TextConfig;


/**
 * Точка входа приложения chat-worker.
 *
 * <p>Включает планирование задач ({@code @EnableScheduling}) и сканирование
 * свойств конфигурации ({@code @ConfigurationPropertiesScan}). Импортирует
 * {@link TextConfig} для работы с шаблонами логов.</p>
 */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
@Import({TextConfig.class})
public class ChatWorkerApplication {

    /**
     * Запускает приложение chat-worker.
     *
     * @param args аргументы командной строки, передаваемые в {@link SpringApplication#run(Class, String[])}
     */
    public static void main(String[] args) {
        SpringApplication.run(ChatWorkerApplication.class, args);
    }

}
