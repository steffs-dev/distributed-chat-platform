package ru.otus.java.advanced.graduation.chatapi.message.attachment.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageService;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.service.AttachmentService;
import ru.otus.java.advanced.graduation.chatapi.storage.api.FileStorage;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentControllerTest {

    @Mock AttachmentService attachmentService;
    @Mock MessageService messageService;
    @Mock FileStorage fileStorage;
    @Mock MultipartFile file;
    @Mock Resource resource;

    AttachmentController controller;

    @BeforeEach
    void setUp() {
        TextTemplate tt = mock(TextTemplate.class);
        lenient().when(tt.getClassifiedText(any(), anyString(), any(), any(), any())).thenReturn("log");
        controller = new AttachmentController(attachmentService, messageService, fileStorage, tt);
    }

    @Test
    @DisplayName("upload делегирует в messageService.registerUploadedMessage")
    void uploadDelegates() {
        MessageDto dto = MessageDto.builder().id("m-1").build();
        when(messageService.registerUploadedMessage("c-1", "u-1", "cap", "r-1", file)).thenReturn(dto);

        ResponseEntity<MessageDto> resp = controller.upload("u-1", "c-1", "cap", "r-1", file);

        assertThat(resp.getBody()).isSameAs(dto);
    }

    @Test
    @DisplayName("download: path == null → 404")
    void downloadNoPath() {
        Attachment a = Attachment.builder().id("a-1").storagePath(null).build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);

        ResponseEntity<Resource> resp = controller.download("u-1", "a-1");

        assertThat(resp.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("download: ресурс не существует → 404")
    void downloadResourceMissing() {
        Attachment a = Attachment.builder().id("a-1").storagePath("/s").build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);
        when(fileStorage.load("/s")).thenReturn(resource);
        when(resource.exists()).thenReturn(false);

        assertThat(controller.download("u-1", "a-1").getStatusCode().value()).isEqualTo(404);
    }

    @Test
    @DisplayName("download: image → inline, корректные заголовки")
    void downloadImage() throws Exception {
        Attachment a = Attachment.builder().id("a-1").storagePath("/s")
                .contentType("image/png").kind("IMAGE").fileName("pic.png").build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);
        when(fileStorage.load("/s")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);
        when(resource.contentLength()).thenReturn(100L);

        ResponseEntity<Resource> resp = controller.download("u-1", "a-1");

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("inline");
        assertThat(resp.getHeaders().getContentLength()).isEqualTo(100L);
    }

    @Test
    @DisplayName("download: не image → attachment")
    void downloadNonImage() throws Exception {
        Attachment a = Attachment.builder().id("a-1").storagePath("/s")
                .contentType("application/pdf").kind("FILE").fileName("doc.pdf").build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);
        when(fileStorage.load("/s")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);
        when(resource.contentLength()).thenReturn(10L);

        ResponseEntity<Resource> resp = controller.download("u-1", "a-1");

        assertThat(resp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment");
    }

    @Test
    @DisplayName("download: IOException при contentLength → 500")
    void downloadIOException() throws Exception {
        Attachment a = Attachment.builder().id("a-1").storagePath("/s")
                .contentType("image/png").kind("IMAGE").fileName("p.png").build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);
        when(fileStorage.load("/s")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);
        when(resource.contentLength()).thenThrow(new java.io.IOException("broken"));

        assertThat(controller.download("u-1", "a-1").getStatusCode().value()).isEqualTo(500);
    }

    @Test
    @DisplayName("thumb: успех → image/jpeg + путь из thumbPath")
    void thumbSuccess() throws Exception {
        Attachment a = Attachment.builder().id("a-1").storagePath("/s")
                .thumbPath("/t").contentType("image/png").kind("IMAGE").fileName("p.png").build();
        when(attachmentService.findAccessibleAttachment("a-1", "u-1")).thenReturn(a);
        when(fileStorage.load("/t")).thenReturn(resource);
        when(resource.exists()).thenReturn(true);
        when(resource.contentLength()).thenReturn(5L);

        ResponseEntity<Resource> resp = controller.thumb("u-1", "a-1");

        assertThat(resp.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).isEqualTo("image/jpeg");
    }
}