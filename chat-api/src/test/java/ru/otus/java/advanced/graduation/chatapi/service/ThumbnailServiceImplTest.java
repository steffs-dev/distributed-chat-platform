package ru.otus.java.advanced.graduation.chatapi.service;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.util.unit.DataSize;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatapi.storage.service.ThumbnailServiceImpl;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

public class ThumbnailServiceImplTest {
    @TempDir Path tmp;
    private ThumbnailService service;

    private static AttachmentsProperties props() {
        return new AttachmentsProperties(
                "./data/attachments",
                DataSize.ofMegabytes(20), DataSize.ofMegabytes(25),
                Set.of("image/png"), Set.of("image/png"),
                264, 180, 256, DataSize.ofMegabytes(5));
    }

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        service = new ThumbnailServiceImpl(new TextTemplate(ms), props());
    }

    private Path png(int w, int h) throws Exception {
        Path p = tmp.resolve(w + "x" + h + ".png");
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "png", p.toFile());
        return p;
    }

    @Test
    @DisplayName("Превью вписывается в габарит с сохранением пропорций")
    void fitInside() throws Exception {
        BufferedImage out = service.render(png(4000, 3000));

        assertThat(out).isNotNull();
        assertThat(out.getWidth()).isLessThanOrEqualTo(264);
        assertThat(out.getHeight()).isLessThanOrEqualTo(180);
        assertThat((double) out.getWidth() / out.getHeight()).isCloseTo(4.0 / 3, within(0.05));
    }

    @Test
    @DisplayName("Маленькая картинка не растягивается")
    void noUpscale() throws Exception {
        BufferedImage out = service.render(png(100, 60));
        assertThat(out.getWidth()).isEqualTo(100);
        assertThat(out.getHeight()).isEqualTo(60);
    }

    @Test
    @DisplayName("Аватар — ровно квадрат нужного размера")
    void square() throws Exception {
        BufferedImage out = service.renderSquare(png(1600, 900), 256);
        assertThat(out.getWidth()).isEqualTo(256);
        assertThat(out.getHeight()).isEqualTo(256);
    }

    @Test
    @DisplayName("Нет декодера (не картинка) → null, загрузка не падает")
    void notAnImage() throws Exception {
        Path txt = Files.writeString(tmp.resolve("a.txt"), "hello");
        assertThat(service.render(txt)).isNull();
    }

    @Test
    void missingFile() {
        assertThat(service.render(tmp.resolve("nope.png"))).isNull();
    }

    @Test
    void invalidTargetSize() throws Exception {
        Path p = png(10, 10);
        assertThatThrownBy(() -> service.renderSquare(p, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
