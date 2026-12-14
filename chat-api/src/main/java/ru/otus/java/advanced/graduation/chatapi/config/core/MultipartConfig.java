package ru.otus.java.advanced.graduation.chatapi.config.core;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Конфигурация multipart-загрузки файлов.
 *
 * <p>Настраивает временную директорию, лимиты размера файла и запроса
 * на основе {@link AttachmentsProperties}.</p>
 */
@Configuration
public class MultipartConfig {

    /**
     * Создаёт {@link MultipartConfigElement} для сервлета.
     *
     * <p>Создаёт временную директорию, если её нет. Лимиты берутся
     * из {@link AttachmentsProperties}.</p>
     *
     * @param props свойства вложений
     * @return настроенный элемент конфигурации multipart
     * @throws IOException если не удалось создать временную директорию
     */
    @Bean
    public MultipartConfigElement multipartConfigElement(AttachmentsProperties props) throws IOException {
        Path temp = props.tempPath();
        Files.createDirectories(temp);

        MultipartConfigFactory factory = new MultipartConfigFactory();
        factory.setLocation(temp.toString());
        factory.setMaxFileSize(props.maxSize());
        factory.setMaxRequestSize(props.maxRequestSize());
        factory.setFileSizeThreshold(DataSize.ofBytes(0));
        return factory.createMultipartConfig();
    }
}
