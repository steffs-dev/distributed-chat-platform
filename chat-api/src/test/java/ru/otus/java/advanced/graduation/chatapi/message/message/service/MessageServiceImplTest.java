package ru.otus.java.advanced.graduation.chatapi.message.message.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import ru.otus.java.advanced.graduation.chatapi.config.properties.ValidationProperties;
import ru.otus.java.advanced.graduation.chatapi.message.api.MessageCreatedEvent;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.model.Attachment;
import ru.otus.java.advanced.graduation.chatapi.message.attachment.service.AttachmentService;
import ru.otus.java.advanced.graduation.chatapi.message.message.model.Message;
import ru.otus.java.advanced.graduation.chatapi.message.message.repository.MessageRepository;
import ru.otus.java.advanced.graduation.chatapi.user.api.UserInfoFacade;
import ru.otus.java.advanced.graduation.chatcommon.checker.ParticipantChecker;
import ru.otus.java.advanced.graduation.chatcommon.dto.IncomingMessageDto;
import ru.otus.java.advanced.graduation.chatcommon.dto.MessageDto;
import ru.otus.java.advanced.graduation.chatcommon.enums.MessageType;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceImplTest {

    @Mock MessageRepository messageRepository;
    @Mock AttachmentService attachmentService;
    @Mock ParticipantChecker participantChecker;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock UserInfoFacade userInfoFacade;
    @Mock ValidationProperties validation;
    @Mock TransactionTemplate transactionTemplate;
    @Mock MultipartFile file;

    MessageServiceImpl service;

    @BeforeEach
    void setUp() {
        TextTemplate tt = mock(TextTemplate.class);
        lenient().when(tt.format(anyString())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(tt.format(anyString(), any(Object[].class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(tt.getClassifiedText(any(), anyString(), any(), any())).thenReturn("log");
        lenient().when(tt.getClassifiedText(any(), anyString(), any())).thenReturn("log");
        service = new MessageServiceImpl(messageRepository, attachmentService,
                participantChecker, eventPublisher, userInfoFacade, tt, validation, transactionTemplate);
    }

    private IncomingMessageDto dto(String content) {
        return IncomingMessageDto.builder()
                .messageId("550e8400-e29b-41d4-a716-446655440000")
                .conversationId("c-1")
                .senderId("u-1")
                .content(content)
                .replyTo(null)
                .build();
    }

    @Test
    @DisplayName("handle: не-участник получает AccessDeniedException (не broadcast)")
    void handleNonParticipant() {
        when(participantChecker.isBroadcast("c-1")).thenReturn(false);
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(false);

        assertThatThrownBy(() -> service.handle(dto("hi")))
                .isInstanceOf(AccessDeniedException.class);
        verify(messageRepository, never()).insertReply(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("handle: не-участник broadcast — та же ошибка")
    void handleNonParticipantBroadcast() {
        when(participantChecker.isBroadcast("c-1")).thenReturn(true);
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(false);

        assertThatThrownBy(() -> service.handle(dto("hi")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("handle: пустой content → IllegalArgumentException")
    void handleEmptyContent() {
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);

        assertThatThrownBy(() -> service.handle(dto("   ")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("handle: content null → IllegalArgumentException")
    void handleNullContent() {
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);

        assertThatThrownBy(() -> service.handle(dto(null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("handle: content длиннее лимита → IllegalArgumentException")
    void handleContentTooLong() {
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(true);
        when(validation.messageMax()).thenReturn(5);

        assertThatThrownBy(() -> service.handle(dto("longer")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("handle: невалидный UUID → IllegalArgumentException из UUID.fromString")
    void handleBrokenUuid() {
        IncomingMessageDto d = IncomingMessageDto.builder()
                .messageId("not-uuid").conversationId("c-1").senderId("u-1").content("x").build();
        assertThatThrownBy(() -> service.handle(d))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("handle: дубликат (inserted=0) — событие не публикуется")
    void handleDuplicate() {
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);
        when(messageRepository.insertReply(any(), any(), any(), any(), any(), any(), any())).thenReturn(0);

        service.handle(dto("hi"));

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("handle: успех -> publishEvent MessageCreatedEvent")
    void handleSuccess() {
        when(participantChecker.canWrite("c-1", "u-1"))
                .thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);
        when(messageRepository.insertReply(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        service.handle(dto("hi"));

        ArgumentCaptor<MessageCreatedEvent> captor =
                ArgumentCaptor.forClass(MessageCreatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().senderNickname()).isEqualTo("Boss");
    }

    @Test
    @DisplayName("handle: broadcast -> тип SYSTEM")
    void handleBroadcast() {
        when(participantChecker.isBroadcast("c-1")).thenReturn(true);
        when(participantChecker.canWrite("c-1", "u-1"))
                .thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);
        when(messageRepository.insertReply(any(), any(), any(), any(),
                eq(MessageType.SYSTEM.getType()), any(), any()))
                .thenReturn(1);
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        service.handle(dto("hi"));

        ArgumentCaptor<MessageCreatedEvent> captor = ArgumentCaptor.forClass(MessageCreatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(MessageType.SYSTEM.getType());
    }

    @Test
    @DisplayName("handle: replyToId есть в чате → resolveReply")
    void handleWithReply() {
        when(participantChecker.canWrite("c-1", "u-1")).thenReturn(true);
        when(validation.messageMax()).thenReturn(4000);
        when(messageRepository.existsInConversation("r-1", "c-1")).thenReturn(true);
        Message reply = Message.builder().id("r-1").conversationId("c-1")
                .senderId("u-2").content("orig").type("TEXT").isDeleted(false).build();
        when(messageRepository.findById("r-1")).thenReturn(Optional.of(reply));
        when(attachmentService.findByMessageId("r-1")).thenReturn(Optional.empty());
        when(userInfoFacade.getNicknameByUserId("u-2")).thenReturn("Bob");
        when(messageRepository.insertReply(any(), any(), any(), any(), any(), any(), eq("r-1"))).thenReturn(1);
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        IncomingMessageDto d = dto("hi");
        d = IncomingMessageDto.builder()
                .messageId(d.messageId()).conversationId("c-1").senderId("u-1")
                .content("hi").replyTo("r-1").build();
        service.handle(d);

        verify(eventPublisher).publishEvent(any(MessageCreatedEvent.class));
    }

    @Test
    @DisplayName("history: пустой результат репозитория → пустой список")
    void historyEmpty() {
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(List.of());
        assertThat(service.history("c-1", 50)).isEmpty();
    }

    @Test
    @DisplayName("history: null из репозитория → пустой список")
    void historyNull() {
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(null);
        assertThat(service.history("c-1", 50)).isEmpty();
    }

    @Test
    @DisplayName("history: сообщение без reply/attachment")
    void historyPlainMessage() {
        Message m = Message.builder().id("m-1").conversationId("c-1").senderId("u-1")
                .content("hi").type("TEXT").createdAt(LocalDateTime.now())
                .isDeleted(false).build();
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(List.of(m));
        when(attachmentService.findByMessageIds(List.of("m-1"))).thenReturn(List.of());
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        List<MessageDto> result = service.history("c-1", 50);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("m-1");
        assertThat(result.get(0).attachment()).isNull();
        assertThat(result.get(0).replyTo()).isNull();
    }

    @Test
    @DisplayName("history: сообщение с attachment")
    void historyWithAttachment() {
        Message m = Message.builder().id("m-1").conversationId("c-1").senderId("u-1")
                .content("hi").type("IMAGE").isDeleted(false).build();
        Attachment a = Attachment.builder().id("a-1").messageId("m-1")
                .fileName("pic.png").contentType("image/png").sizeBytes(10L)
                .kind("IMAGE").storagePath("/p").thumbPath("/t").build();
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(List.of(m));
        when(attachmentService.findByMessageIds(List.of("m-1"))).thenReturn(List.of(a));
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        MessageDto result = service.history("c-1", 50).get(0);

        assertThat(result.attachment()).isNotNull();
        assertThat(result.attachment().thumbUrl()).isEqualTo("/api/v1/attachments/a-1/thumb");
    }

    @Test
    @DisplayName("history: replyTo указывает на удалённое → reply null")
    void historyReplyDeleted() {
        Message m = Message.builder().id("m-1").conversationId("c-1").senderId("u-1")
                .content("hi").type("TEXT").replyToId("r-1").isDeleted(false).build();
        Message reply = Message.builder().id("r-1").conversationId("c-1").senderId("u-2")
                .content("orig").type("TEXT").isDeleted(true).build();
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(List.of(m));
        when(messageRepository.findByIds(List.of("r-1"))).thenReturn(List.of(reply));
        when(attachmentService.findByMessageIds(anyList())).thenReturn(List.of());
        when(userInfoFacade.getNicknameByUserId(anyString())).thenReturn("Boss");

        MessageDto result = service.history("c-1", 50).get(0);

        assertThat(result.replyTo()).isNull();
    }

    @Test
    @DisplayName("history: replyTo живой → ReplyPreview с attachment и thumbUrl")
    void historyReplyAlive() {
        Message m = Message.builder().id("m-1").conversationId("c-1").senderId("u-1")
                .content("hi").type("TEXT").replyToId("r-1").isDeleted(false).build();
        Message reply = Message.builder().id("r-1").conversationId("c-1").senderId("u-2")
                .content("orig").type("IMAGE").isDeleted(false).build();
        Attachment replyAtt = Attachment.builder().id("a-2").messageId("r-1")
                .kind("IMAGE").thumbPath("/t").build();
        when(messageRepository.findLast(eq("c-1"), anyInt())).thenReturn(List.of(m));
        when(messageRepository.findByIds(List.of("r-1"))).thenReturn(List.of(reply));
        when(attachmentService.findByMessageIds(List.of("m-1"))).thenReturn(List.of());
        when(attachmentService.findByMessageIds(List.of("r-1"))).thenReturn(List.of(replyAtt));
        when(userInfoFacade.getNicknameByUserId(anyString())).thenReturn("Nick");

        MessageDto result = service.history("c-1", 50).get(0);

        assertThat(result.replyTo()).isNotNull();
        assertThat(result.replyTo().attachmentId()).isEqualTo("a-2");
        assertThat(result.replyTo().thumbUrl()).isEqualTo("/api/v1/attachments/a-2/thumb");
    }

    @Test
    @DisplayName("deleteMessage: не найдено → IllegalArgumentException")
    void deleteNotFound() {
        when(messageRepository.findById("m-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.deleteMessage("m-1", "u-1", false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("deleteMessage: не автор и не админ → AccessDeniedException")
    void deleteNotAuthor() {
        Message m = Message.builder().id("m-1").senderId("u-2").conversationId("c-1").build();
        when(messageRepository.findById("m-1")).thenReturn(Optional.of(m));

        assertThatThrownBy(() -> service.deleteMessage("m-1", "u-1", false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("deleteMessage: автор → softDelete + publishEvent")
    void deleteByAuthor() {
        Message m = Message.builder().id("m-1").senderId("u-1").conversationId("c-1").build();
        when(messageRepository.findById("m-1")).thenReturn(Optional.of(m));
        when(participantChecker.getParticipantIds("c-1")).thenReturn(List.of("u-1", "u-2"));

        service.deleteMessage("m-1", "u-1", false);

        verify(messageRepository).softDelete("m-1");
        verify(eventPublisher).publishEvent(any(MessageDeletedEvent.class));
    }

    @Test
    @DisplayName("deleteMessage: админ → softDelete без проверки авторства")
    void deleteByAdmin() {
        Message m = Message.builder().id("m-1").senderId("u-2").conversationId("c-1").build();
        when(messageRepository.findById("m-1")).thenReturn(Optional.of(m));
        when(participantChecker.getParticipantIds("c-1")).thenReturn(List.of("u-1", "u-2"));

        service.deleteMessage("m-1", "u-1", true);

        verify(messageRepository).softDelete("m-1");
    }

    @Test
    @DisplayName("registerUploadedMessage: успех → publishEvent + возврат DTO")
    void registerUploadedSuccess() {
        Attachment att = Attachment.builder().id("a-1").messageId("m-1").kind("IMAGE")
                .fileName("f.png").contentType("image/png").sizeBytes(10L)
                .storagePath("/s").thumbPath("/t").build();
        when(attachmentService.upload("c-1", "u-1", file)).thenReturn(att);
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        when(messageRepository.insertReply(any(), any(), any(), any(), any(), any(), any())).thenReturn(1);
        when(userInfoFacade.getNicknameByUserId("u-1")).thenReturn("Boss");

        MessageDto dto = service.registerUploadedMessage("c-1", "u-1", "cap", null, file);

        assertThat(dto.id()).isEqualTo("m-1");
        verify(attachmentService).insertAttachment(att);
        verify(eventPublisher).publishEvent(any(MessageCreatedEvent.class));
    }

    @Test
    @DisplayName("registerUploadedMessage: inserted=0 → IllegalStateException + delete attachment")
    void registerUploadedDuplicate() {
        Attachment att = Attachment.builder().id("a-1").messageId("m-1").kind("IMAGE")
                .fileName("f.png").contentType("image/png").sizeBytes(10L).storagePath("/s").build();
        when(attachmentService.upload("c-1", "u-1", file)).thenReturn(att);
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        when(messageRepository.insertReply(any(), any(), any(), any(), any(), any(), any())).thenReturn(0);

        assertThatThrownBy(() -> service.registerUploadedMessage("c-1", "u-1", null, null, file))
                .isInstanceOf(IllegalStateException.class);
        verify(attachmentService).delete(att);
    }

    @Test
    @DisplayName("registerUploadedMessage: RuntimeException → delete attachment + rethrow")
    void registerUploadedError() {
        Attachment att = Attachment.builder().id("a-1").messageId("m-1").kind("IMAGE").build();
        when(attachmentService.upload("c-1", "u-1", file)).thenReturn(att);
        when(transactionTemplate.execute(any())).thenThrow(new RuntimeException("boom"));

        assertThatThrownBy(() -> service.registerUploadedMessage("c-1", "u-1", null, null, file))
                .isInstanceOf(RuntimeException.class);
        verify(attachmentService).delete(att);
    }
}