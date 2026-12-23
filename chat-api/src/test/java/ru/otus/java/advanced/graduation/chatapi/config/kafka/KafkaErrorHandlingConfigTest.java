package ru.otus.java.advanced.graduation.chatapi.config.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.PartitionInfo;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.support.SendResult;
import ru.otus.java.advanced.graduation.chatcommon.constants.AppConstants;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Инварианты конфигурации обработки ошибок Kafka.
 *
 * <p>Брокер не нужен: проверяются объявленные топики, маршрутизация в DLT
 * и корректность шаблонов логирования.</p>
 */
class KafkaErrorHandlingConfigTest {

    private static final String DLT = AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC_DLT;

    private KafkaTemplate<String, String> kafka;
    private KafkaErrorHandlingConfig errors;
    private KafkaTopicsConfig topics;
    private TextTemplate text;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasename("messages");
        ms.setDefaultEncoding("UTF-8");
        text = new TextTemplate(ms);

        kafka = mock(KafkaTemplate.class);
        errors = new KafkaErrorHandlingConfig(kafka, text);
        topics = new KafkaTopicsConfig();
    }

    /** Все @Bean-методы без аргументов, возвращающие NewTopic, у переданного конфигу. */
    private static List<NewTopic> declaredTopics(Object config) {
        List<NewTopic> result = new ArrayList<>();
        for (Method m : config.getClass().getDeclaredMethods()) {
            if (m.isAnnotationPresent(Bean.class)
                    && m.getParameterCount() == 0
                    && NewTopic.class.isAssignableFrom(m.getReturnType())) {
                try {
                    m.setAccessible(true);
                    result.add((NewTopic) m.invoke(config));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Не удалось вызвать " + m.getName(), e);
                }
            }
        }
        return result;
    }

    private List<NewTopic> allTopics() {
        List<NewTopic> all = new ArrayList<>(declaredTopics(topics));
        all.addAll(declaredTopics(errors));
        return all;
    }

    @Test
    @DisplayName("РЕГРЕССИЯ: один топик — один бин")
    void eachTopicDeclaredExactlyOnce() {
        assertThat(allTopics()).extracting(NewTopic::name).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("РЕГРЕССИЯ: DLT обязан иметь столько же партиций, сколько источник")
    void dltPartitionsMatchSource() {
        NewTopic source = topics.incomingMessagesTopic();
        NewTopic dlt = allTopics().stream()
                .filter(t -> t.name().equals(source.name() + ".DLT"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("DLT-топик не объявлен"));

        assertThat(dlt.numPartitions()).isEqualTo(source.numPartitions());
        assertThat(dlt.numPartitions())
                .isEqualTo(AppConstants.Defaults.INCOMING_MESSAGES_PARTITIONS);
    }

    @Test
    @DisplayName("Имя DLT строится от константы, а не хардкодом")
    void dltNameDerivedFromConstant() {
        assertThat(allTopics()).extracting(NewTopic::name).contains(DLT);
        assertThat(DLT).isEqualTo(AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC + ".DLT");
    }

    @Test
    @DisplayName("Неизменяемая ошибка уходит в DLT с первой попытки")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void permanentErrorGoesStraightToDlt() {
        when(kafka.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        DefaultErrorHandler handler = errors.kafkaErrorHandler();
        clearInvocations(kafka);   // конструктор recoverer уже дергал шаблон

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC, 0, 0L, "k", "v");

        boolean recovered = handler.handleOne(
                new IllegalArgumentException("битый контент"),
                record, mock(Consumer.class), mock(MessageListenerContainer.class));

        assertThat(recovered).isTrue();

        ArgumentCaptor<ProducerRecord> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafka).send(captor.capture());
        assertThat(captor.getValue().topic()).isEqualTo(DLT);
        // partition намеренно не проверяем: recoverer обнуляет его,
        // если не смог подтвердить метаданные топика — партицию выберет продюсер
    }

    @Test
    @DisplayName("Транзиентная ошибка не восстанавливается с первой попытки")
    @SuppressWarnings("unchecked")
    void transientErrorIsRetried() {
        DefaultErrorHandler handler = errors.kafkaErrorHandler();
        clearInvocations(kafka);

        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                AppConstants.ConversationTopics.NEW_MESSAGE_TOPIC, 0, 0L, "k", "v");

        assertThat(handler.handleOne(
                new IllegalStateException("БД недоступна"),
                record, mock(Consumer.class), mock(MessageListenerContainer.class))).isFalse();

        verify(kafka, never()).send(any(ProducerRecord.class));
    }

    @Test
    @DisplayName("РЕГРЕССИЯ: шаблоны retry-лога обязаны быть валидным MessageFormat ({0}, не {})")
    void retryLogTemplatesAreFormattable() {
        assertThatCode(() -> text.format("kafka.retry.attempt",
                "chat.messages.incoming", 0, 42L, 1, "boom"))
                .doesNotThrowAnyException();

        assertThatCode(() -> text.format("kafka.partition.range.fail", 5))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Аргументы подставляются, а не теряются")
    void retryLogArgumentsAreRendered() {
        String rendered = text.format("kafka.retry.attempt", "topic-x", 2, 99L, 3, "причина");

        assertThat(rendered).contains("topic-x", "99", "причина");
        assertThat(rendered).doesNotContain("{}", "{0}");
    }
}