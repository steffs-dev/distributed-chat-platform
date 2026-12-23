package ru.otus.java.advanced.graduation.chatapi.storage;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.storage.local.LocalFileStorage;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class LocalFileStorageTest {

    @TempDir Path tmp;
    private LocalFileStorage storage;

    @BeforeEach
    void setUp() throws Exception {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");

        AttachmentsProperties props = new AttachmentsProperties(
                tmp.resolve("attachments").toString(),
                DataSize.ofMegabytes(20), DataSize.ofMegabytes(25),
                Set.of("image/png"), Set.of("image/png"),
                264, 180, 256, DataSize.ofMegabytes(5));

        storage = new LocalFileStorage(new TextTemplate(ms), props);
    }

    @Test
    @DisplayName("Каталоги создаются при старте: хранилище и соседний temp на том же томе")
    void directoriesCreated() {
        assertThat(tmp.resolve("attachments")).isDirectory();
        assertThat(tmp.resolve("uploads-tmp")).isDirectory();
    }

    @Test
    @DisplayName("Path traversal в resolve отсекается")
    void resolveRejectsTraversal() {
        assertThatThrownBy(() -> storage.resolve("../../etc/passwd"))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> storage.resolve("2026-11-28/../../../../windows/win.ini"))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void storeWritesUnderDateShard() throws Exception {
        String rel = storage.store("att-1", "png",
                new MockMultipartFile("file", "a.png", "image/png", new byte[]{1, 2, 3}));

        assertThat(rel).startsWith(java.time.LocalDate.now().toString()).endsWith("att-1.png");
        assertThat(storage.resolve(rel)).exists();
        assertThat(Files.size(storage.resolve(rel))).isEqualTo(3);
    }

    @Test
    void storeWithoutExtension() throws Exception {
        String rel = storage.store("att-2", "",
                new MockMultipartFile("file", "noext", "application/pdf", new byte[]{1}));
        assertThat(rel).endsWith("att-2").doesNotContain(".");
    }

    @Test
    void storeThumbnailAndImage() throws Exception {
        BufferedImage img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);

        String thumb = storage.storeThumbnail("att-3", img);
        assertThat(thumb).endsWith("_thumb.jpg");
        assertThat(ImageIO.read(storage.resolve(thumb).toFile())).isNotNull();

        String avatar = storage.storeImage("avatars/u-1.jpg", img);
        assertThat(avatar).isEqualTo("avatars/u-1.jpg");
        assertThat(storage.resolve(avatar)).exists();
    }

    @Test
    @DisplayName("delete идемпотентен и не бросает на несуществующем файле")
    void deleteIsIdempotent() throws Exception {
        String rel = storage.store("att-4", "png",
                new MockMultipartFile("file", "a.png", "image/png", new byte[]{1}));

        storage.delete(rel);
        assertThatCode(() -> storage.delete(rel)).doesNotThrowAnyException();
        assertThatCode(() -> storage.delete("never/existed.png")).doesNotThrowAnyException();
    }

    @Test
    void loadReportsExistence() {
        assertThat(storage.load("missing.png").exists()).isFalse();
    }
}