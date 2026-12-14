package ru.otus.java.advanced.graduation.chatapi.message.attachment;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import ru.otus.java.advanced.graduation.chatapi.config.properties.AttachmentsProperties;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.repository.AttachmentRepository;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.service.AttachmentService;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatapi.storage.api.ThumbnailService;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

    @Mock FileStorage storage;
    @Mock ParticipantChecker checker;
    @Mock AttachmentRepository repository;
    @Mock ThumbnailService thumbnails;

    private AttachmentService service;
    private AttachmentsProperties props;

    private static TextTemplate templates() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        return new TextTemplate(ms);
    }

    private static AttachmentsProperties props(Set<String> allowed) {
        return new AttachmentsProperties("./data/attachments",
                DataSize.ofMegabytes(20), DataSize.ofMegabytes(25),
                allowed, Set.of("image/png", "image/jpeg"),
                264, 180, 256, DataSize.ofMegabytes(5));
    }

    @BeforeEach
    void setUp() {
        props = props(Set.of("image/png", "image/jpeg", "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        service = new AttachmentService(storage, checker, repository, thumbnails, templates(), props);
        lenient().when(checker.canWrite(anyString(), anyString())).thenReturn(true);
    }

    private MockMultipartFile file(String name, String type, int bytes) {
        return new MockMultipartFile("file", name, type, new byte[bytes]);
    }

    @Test
    void rejectsWhenCannotWrite() {
        when(checker.canWrite("c-1", "u-1")).thenReturn(false);
        assertThatThrownBy(() -> service.upload("c-1", "u-1", file("a.png", "image/png", 10)))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsEmptyAndOversized() {
        assertThatThrownBy(() -> service.upload("c-1", "u-1", file("a.png", "image/png", 0)))
                .isInstanceOf(IllegalArgumentException.class);

        byte[] big = new byte[(int) props.maxSize().toBytes() + 1];
        assertThatThrownBy(() -> service.upload("c-1", "u-1",
                new MockMultipartFile("file", "big.png", "image/png", big)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnsupportedType() {
        assertThatThrownBy(() -> service.upload("c-1", "u-1", file("a.exe", "application/x-msdownload", 10)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Имя файла санитизируется: разделители пути и управляющие символы вырезаются")
    void sanitizesTraversalName() throws Exception {
        when(storage.store(anyString(), anyString(), any())).thenReturn("2026-11-28/x.png");
        when(storage.resolve(anyString())).thenReturn(Path.of("data/attachments/2026-11-28/x.png"));
        when(thumbnails.render(any())).thenReturn(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB));
        when(storage.storeThumbnail(anyString(), any())).thenReturn("2026-11-28/x_thumb.jpg");

        Attachment a = service.upload("c-1", "u-1",
                file("../../etc/passwd\u0000.png", "image/png", 10));

        assertThat(a.getFileName()).doesNotContain("/", "\\", "\u0000");
        assertThat(a.getStoragePath()).doesNotContain("..");
    }

    @Test
    @DisplayName("Расширение берётся только из безопасного шаблона [a-z0-9]{1,8}")
    void extensionWhitelist() throws Exception {
        when(storage.store(anyString(), anyString(), any())).thenReturn("p");

        service.upload("c-1", "u-1", file("archive.tar.EXE-BAD", "application/pdf", 10));

        ArgumentCaptor<String> ext = ArgumentCaptor.forClass(String.class);
        verify(storage).store(anyString(), ext.capture(), any());
        assertThat(ext.getValue()).isEmpty();
    }

    @Test
    @DisplayName("Для не-картинки превью не строится")
    void noThumbForNonImage() throws Exception {
        when(storage.store(anyString(), anyString(), any())).thenReturn("p");

        Attachment a = service.upload("c-1", "u-1", file("doc.pdf", "application/pdf", 10));

        assertThat(a.getKind()).isEqualTo("FILE");
        assertThat(a.getThumbPath()).isNull();
        verifyNoInteractions(thumbnails);
    }

    @Test
    @DisplayName("Сбой сохранения превью не роняет загрузку — thumbPath остаётся null")
    void thumbFailureIsTolerated() throws Exception {
        when(storage.store(anyString(), anyString(), any())).thenReturn("p");
        when(storage.resolve(anyString())).thenReturn(Path.of("p"));
        when(thumbnails.render(any())).thenReturn(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB));
        when(storage.storeThumbnail(anyString(), any())).thenThrow(new java.io.IOException("disk full"));

        Attachment a = service.upload("c-1", "u-1", file("a.png", "image/png", 10));

        assertThat(a.getStoragePath()).isEqualTo("p");
        assertThat(a.getThumbPath()).isNull();
    }

    @Test
    void deleteRemovesBothFiles() {
        Attachment a = Attachment.builder().storagePath("orig").thumbPath("thumb").build();
        service.delete(a);
        verify(storage).delete("orig");
        verify(storage).delete("thumb");
    }

    @Test
    void findAccessibleChecksMembership() {
        Attachment a = Attachment.builder().id("a-1").conversationId("c-1").build();
        when(repository.findById("a-1")).thenReturn(Optional.of(a));
        when(checker.isParticipant("c-1", "u-2")).thenReturn(false);

        assertThatThrownBy(() -> service.findAccessibleAttachment("a-1", "u-2"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void findAccessibleMissingIsBadRequest() {
        when(repository.findById("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findAccessibleAttachment("ghost", "u-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}