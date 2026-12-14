package ru.otus.java.advanced.graduation.chatcommon.event;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.otus.java.advanced.graduation.chatcommon.dto.*;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageDeletedEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.MessageRejectedEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.NewConversationEvent;
import ru.otus.java.advanced.graduation.chatcommon.event.SessionTermination;
import ru.otus.java.advanced.graduation.chatcommon.utils.JsonUtil;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EventContractTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 28, 17, 0);

    @Test
    void messageDeletedRoundTrip() throws Exception {
        MessageDeletedEvent e = MessageDeletedEvent.builder()
                .messageId("m-1").conversationId("c-1").actorId("u-1")
                .recipientIds(List.of("u-1", "u-2")).build();

        MessageDeletedEvent back = JsonUtil.fromJson(JsonUtil.toJson(e), MessageDeletedEvent.class);
        assertThat(back).isEqualTo(e);
        assertThat(back.recipientIds()).containsExactly("u-1", "u-2");
    }

    @Test
    @DisplayName("Событие старого формата без recipientIds десериализуется в null, а не падает")
    void deletedEventToleratesMissingRecipients() throws Exception {
        String legacy = """
                {"messageId":"m-1","conversationId":"c-1","actorId":"u-1"}
                """;
        assertThat(JsonUtil.fromJson(legacy, MessageDeletedEvent.class).recipientIds()).isNull();
    }

    @Test
    void publishedEventCarriesAttachmentAndReply() throws Exception {
        MessagePublishedEvent e = MessagePublishedEvent.builder()
                .message(MessageDto.builder().id("m-2").conversationId("c-1").senderId("u-1")
                        .content("hi").createdAt(AT).type("IMAGE")
                        .attachment(AttachmentDto.builder().id("a-1").fileName("p.png")
                                .contentType("image/png").size(10).kind("IMAGE")
                                .url("/api/v1/attachments/a-1")
                                .thumbUrl("/api/v1/attachments/a-1/thumb").build())
                        .replyTo(ReplyPreview.builder().id("m-1").senderId("u-2")
                                .content("parent").kind("TEXT").build())
                        .build())
                .recipientIds(List.of("u-2")).build();

        assertThat(JsonUtil.fromJson(JsonUtil.toJson(e), MessagePublishedEvent.class)).isEqualTo(e);
    }

    @Test
    void rejectedAndTerminationAndNewConversation() throws Exception {
        MessageRejectedEvent r = MessageRejectedEvent.builder()
                .messageId("m-1").conversationId("c-1").userId("u-1").reason("нет прав").build();
        assertThat(JsonUtil.fromJson(JsonUtil.toJson(r), MessageRejectedEvent.class)).isEqualTo(r);

        SessionTermination t = SessionTermination.builder()
                .userId("u-1").reason("бан").type("BAN").build();
        assertThat(JsonUtil.fromJson(JsonUtil.toJson(t), SessionTermination.class)).isEqualTo(t);

        NewConversationEvent n = NewConversationEvent.builder()
                .conversationId("c-2").conversationName("Team").conversationType("GROUP").creatorId("u-1").build();
        assertThat(JsonUtil.fromJson(JsonUtil.toJson(n), NewConversationEvent.class)).isEqualTo(n);
    }

    @Test
    @DisplayName("WsSendCommand принимает replyToId — иначе цитаты теряются на шлюзе")
    void wsCommandCarriesReplyId() throws Exception {
        String fromClient = """
                {"messageId":"m-1","conversationId":"c-1","content":"hi","replyToId":"m-0"}
                """;
        assertThat(JsonUtil.fromJson(fromClient, WsSendCommand.class).replyToId()).isEqualTo("m-0");
    }
}