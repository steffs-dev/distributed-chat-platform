/**
 * Публичный API модуля conversation для внешних потребителей.
 *
 * <p>Пакет объявлен как именованный интерфейс {@code conversation-api}
 * модуля Spring Modulith: наружу доступны только типы этого пакета —
 * {@link ru.otus.java.advanced.graduation.chatapi.conversation.api.UserConversationFacade}
 * и {@link ru.otus.java.advanced.graduation.chatapi.conversation.api.ConversationSummary}.
 * Реализация модуля и его внутренние пакеты ({@code service}, {@code repository},
 * {@code model}, {@code dto}, {@code facade}, {@code core}, {@code controller})
 * остаются закрытыми для других модулей.
 */
@NamedInterface("conversation-api")
package ru.otus.java.advanced.graduation.chatapi.conversation.api;

import org.springframework.modulith.NamedInterface;
