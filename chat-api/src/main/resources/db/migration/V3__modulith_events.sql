-- Event Publication Registry для внутренних событий модулей
CREATE TABLE event_publication (
    id VARCHAR(36) PRIMARY KEY,
    listener_id VARCHAR(512) NOT NULL,
    event_type VARCHAR(512) NOT NULL,
    serialized_event TEXT NOT NULL,
    publication_date TIMESTAMP NOT NULL,
    completion_date TIMESTAMP
);

CREATE INDEX idx_event_publication_completion
    ON event_publication (completion_date)
    WHERE completion_date IS NULL;

CREATE INDEX idx_event_publication_completed
    ON event_publication (completion_date)
    WHERE completion_date IS NOT NULL;