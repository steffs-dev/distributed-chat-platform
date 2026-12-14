package ru.otus.java.advanced.graduation.chatcommon.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

/**
 * Конфигурация бинов для локализованного форматирования текста.
 */
@Configuration
public class TextConfig {

    /**
     * Создаёт бин {@link TextTemplate} для форматирования и окрашивания сообщений.
     *
     * @param messageSource источник локализованных сообщений
     * @return экземпляр {@link TextTemplate}
     */
    @Bean
    public TextTemplate textTemplate(MessageSource messageSource) {
        return new TextTemplate(messageSource);
    }
}
