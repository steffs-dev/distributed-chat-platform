package ru.otus.java.advanced.graduation.chatapi.message;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.otus.java.advanced.graduation.chatapi.conversation.repository.ConversationRepository;
import ru.otus.java.advanced.graduation.chatapi.message.message.model.Message;
import ru.otus.java.advanced.graduation.chatapi.message.message.repository.MessageRepository;
import ru.otus.java.advanced.graduation.chatapi.support.AbstractContainerTest;
import ru.otus.java.advanced.graduation.chatapi.user.model.User;
import ru.otus.java.advanced.graduation.chatapi.user.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class MessageRepositoryTest extends AbstractContainerTest {
    @Autowired MessageRepository messages;
    @Autowired UserRepository users;
    @Autowired ConversationRepository conversations;

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 28, 12, 0);

    @BeforeEach
    void seed() {
        users.insertUser(User.builder().id("ut-1").login("ut1").nickname("U1")
                .passwordHash("x").role("USER").isActive(true).createdAt(now).build());
        users.insertUser(User.builder().id("ut-2").login("ut2").nickname("U2")
                .passwordHash("x").role("USER").isActive(true).createdAt(now).build());
        conversations.insertConversation("ct-1", "GROUP", "g", null, "ut-1", now, true, null);
        conversations.insertConversation("ct-2", "GROUP", "g2", null, "ut-1", now, true, null);
    }

    private String insert(String id, String conv, String text, LocalDateTime at, String replyTo) {
        messages.insertReply(id, conv, "ut-1", text, "TEXT", at, replyTo);
        return id;
    }

    @Test
    @DisplayName("РЕГРЕССИЯ: findLast обязан возвращать reply_to_id, иначе цитаты теряются после F5")
    void findLastCarriesReplyToId() {
        insert("m-parent", "ct-1", "parent", now, null);
        insert("m-child", "ct-1", "child", now.plusMinutes(1), "m-parent");

        Message child = messages.findLast("ct-1", 10).stream()
                .filter(m -> m.getId().equals("m-child")).findFirst().orElseThrow();

        assertThat(child.getReplyToId()).isEqualTo("m-parent");
    }

    @Test
    void findLastExcludesDeletedAndForeign() {
        insert("m-1", "ct-1", "a", now, null);
        insert("m-2", "ct-1", "b", now.plusMinutes(1), null);
        insert("m-3", "ct-2", "c", now.plusMinutes(2), null);
        messages.softDelete("m-1");

        assertThat(messages.findLast("ct-1", 10)).extracting(Message::getId).containsExactly("m-2");
    }

    @Test
    void findLastOrderAndLimit() {
        insert("m-1", "ct-1", "a", now, null);
        insert("m-2", "ct-1", "b", now.plusMinutes(1), null);
        insert("m-3", "ct-1", "c", now.plusMinutes(2), null);

        assertThat(messages.findLast("ct-1", 2))
                .extracting(Message::getId).containsExactly("m-3", "m-2");
    }

    @Test
    @DisplayName("Повторная доставка того же messageId не создаёт дубль")
    void idempotentInsert() {
        assertThat(messages.insertIfAbsent("m-1", "ct-1", "ut-1", "a", "TEXT", now)).isEqualTo(1);
        assertThat(messages.insertIfAbsent("m-1", "ct-1", "ut-1", "a", "TEXT", now)).isZero();
        assertThat(messages.findLast("ct-1", 10)).hasSize(1);
    }

    @Test
    @DisplayName("Ответ на сообщение из чужого чата не признаётся валидным")
    void existsInConversation() {
        insert("m-1", "ct-1", "a", now, null);

        assertThat(messages.existsInConversation("m-1", "ct-1")).isTrue();
        assertThat(messages.existsInConversation("m-1", "ct-2")).isFalse();
        messages.softDelete("m-1");
        assertThat(messages.existsInConversation("m-1", "ct-1")).isFalse();
    }

    @Test
    void findByIds() {
        insert("m-1", "ct-1", "a", now, null);
        insert("m-2", "ct-1", "b", now, null);

        assertThat(messages.findByIds(List.of("m-1", "m-2"))).hasSize(2);
    }
}
