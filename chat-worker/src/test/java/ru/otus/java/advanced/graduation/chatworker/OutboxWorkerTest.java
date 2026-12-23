package ru.otus.java.advanced.graduation.chatworker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;
import ru.otus.java.advanced.graduation.chatworker.config.WorkerProperties;
import ru.otus.java.advanced.graduation.chatworker.model.OutboxEvent;
import ru.otus.java.advanced.graduation.chatworker.service.WorkerService;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxWorkerTest {

    @Mock WorkerService workerService;
    @Mock KafkaTemplate<String, String> kafka;
    @Mock WorkerProperties props;
    @Mock SendResult<String, String> sendResult;

    OutboxWorker worker;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        worker = new OutboxWorker(workerService, kafka, new TextTemplate(ms), props);
    }

    private OutboxEvent event(String id, String aggregateId, String payload) {
        return OutboxEvent.builder()
                .id(id)
                .aggregateId(aggregateId)
                .payload(payload)
                .eventType("MESSAGE_PUBLISHED")
                .status("IN_FLIGHT")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("poll: пустая очередь — ни kafka, ни markDone не вызываются")
    void pollEmptyDoesNothing() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any())).thenReturn(List.of());

        worker.poll();

        verify(workerService).claim(10, Duration.ofSeconds(30));
        verifyNoInteractions(kafka);
        verify(workerService, never()).markDone(anyString());
    }

    @Test
    @DisplayName("poll: одно событие публикуется в Kafka и помечается DONE")
    void pollPublishesOneEvent() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any()))
                .thenReturn(List.of(event("e-1", "u-1", "{\"msg\":\"hi\"}")));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        worker.poll();

        verify(kafka).send(
                eq(AppConstants.ConversationTopics.OUTBOUND_MESSAGE_TOPIC),
                eq("u-1"),
                eq("{\"msg\":\"hi\"}"));
        verify(workerService).markDone("e-1");
    }

    @Test
    @DisplayName("poll: несколько событий публикуются и все помечаются DONE")
    void pollPublishesAllEvents() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any())).thenReturn(List.of(
                event("e-1", "u-1", "p1"),
                event("e-2", "u-2", "p2"),
                event("e-3", "u-3", "p3")));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        worker.poll();

        verify(kafka).send(anyString(), eq("u-1"), eq("p1"));
        verify(kafka).send(anyString(), eq("u-2"), eq("p2"));
        verify(kafka).send(anyString(), eq("u-3"), eq("p3"));
        verify(workerService).markDone("e-1");
        verify(workerService).markDone("e-2");
        verify(workerService).markDone("e-3");
    }

    @Test
    @DisplayName("poll: ошибка одного send не мешает остальным; упавшее событие НЕ помечается DONE")
    void pollContinuesOnSendFailure() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any())).thenReturn(List.of(
                event("e-fail", "u-1", "p1"),
                event("e-ok", "u-2", "p2")));

        when(kafka.send(anyString(), eq("u-1"), eq("p1")))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("kafka down")));
        when(kafka.send(anyString(), eq("u-2"), eq("p2")))
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        worker.poll();

        verify(workerService, never()).markDone("e-fail");
        verify(workerService).markDone("e-ok");
    }

    @Test
    @DisplayName("poll: все send падают — ни одно событие не помечено DONE")
    void pollAllSendFailuresLeaveAllPending() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any())).thenReturn(List.of(
                event("e-1", "u-1", "p1"),
                event("e-2", "u-2", "p2")));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("boom")));

        worker.poll();

        verify(workerService, never()).markDone(anyString());
    }

    @Test
    @DisplayName("poll: ошибка markDone не мешает обработке следующих событий")
    void pollContinuesOnMarkDoneFailure() {
        when(props.batchSize()).thenReturn(10);
        when(props.lease()).thenReturn(Duration.ofSeconds(30));
        when(workerService.claim(anyInt(), any())).thenReturn(List.of(
                event("e-1", "u-1", "p1"),
                event("e-2", "u-2", "p2")));
        when(kafka.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(sendResult));
        doThrow(new RuntimeException("db down")).when(workerService).markDone("e-1");

        worker.poll();

        verify(workerService).markDone("e-1");
        verify(workerService).markDone("e-2");
    }

    @Test
    @DisplayName("poll: batchSize и lease берутся из WorkerProperties")
    void pollUsesConfiguredBatchAndLease() {
        Duration lease = Duration.ofSeconds(42);
        when(props.batchSize()).thenReturn(17);
        when(props.lease()).thenReturn(lease);
        when(workerService.claim(17, lease)).thenReturn(List.of());

        worker.poll();

        verify(workerService).claim(17, lease);
    }

    @Test
    @DisplayName("deleteDoneBefore: TTL берётся из WorkerProperties")
    void deleteDoneBeforeUsesConfiguredTtl() {
        Duration ttl = Duration.ofDays(7);
        when(props.outboxTtl()).thenReturn(ttl);
        when(workerService.deleteDoneBefore(ttl)).thenReturn(0);

        worker.deleteDoneBefore();

        verify(workerService).deleteDoneBefore(ttl);
    }

    @Test
    @DisplayName("deleteDoneBefore: >0 удалённых — проходит без исключения")
    void deleteDoneBeforeWithRemovedRows() {
        when(props.outboxTtl()).thenReturn(Duration.ofDays(7));
        when(workerService.deleteDoneBefore(any())).thenReturn(5);

        worker.deleteDoneBefore();

        verify(workerService).deleteDoneBefore(any());
    }

    @Test
    @DisplayName("deleteDoneBefore: 0 удалённых — не логирует и не падает")
    void deleteDoneBeforeWithZeroRemoved() {
        when(props.outboxTtl()).thenReturn(Duration.ofDays(7));
        when(workerService.deleteDoneBefore(any())).thenReturn(0);

        worker.deleteDoneBefore();

        verify(workerService).deleteDoneBefore(any());
    }
}