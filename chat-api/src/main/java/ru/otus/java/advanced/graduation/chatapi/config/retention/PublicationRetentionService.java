package ru.otus.java.advanced.graduation.chatapi.config.retention;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import ru.otus.java.advanced.graduation.chatapi.config.properties.RetentionProperties;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;

/**
 * Сервис очистки завершённых публикаций событий (outbox).
 *
 * <p>Удаляет записи из таблицы {@code event_publication}, у которых
 * установлена {@code completion_date} старше настроенного TTL.</p>
 */
@Slf4j
@Service
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PublicationRetentionService {

    static String DELETE_COMPLETED = """
            DELETE FROM event_publication
            WHERE completion_date IS NOT NULL AND completion_date < ?
            """;

    JdbcTemplate jdbc;
    RetentionProperties props;
    TextTemplate textTemplate;

    /**
     * Удаляет завершённые публикации, старше TTL.
     *
     * @return количество удалённых записей
     */
    public int deleteCompleted() {
        Timestamp before = Timestamp.valueOf(LocalDateTime.now().minus(props.publicationsTtl()));
        int removed = jdbc.update(DELETE_COMPLETED, before);
        if (removed > 0) {
            log.info(textTemplate.getClassifiedText(getClass(),
                    "retention.publications.delete", TextTemplate.LogType.INFO,
                    removed, props.publicationsTtl().toDays()));
        }
        return removed;
    }
}
