CREATE TABLE users
(
    id                VARCHAR(36) PRIMARY KEY,
    login             VARCHAR(100) NOT NULL UNIQUE,
    nickname          VARCHAR(100) NOT NULL,
    password_hash     VARCHAR(255) NOT NULL,
    role              VARCHAR(20)  NOT NULL DEFAULT 'USER',
    is_active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMP    NOT NULL DEFAULT NOW(),
    kicked_at         TIMESTAMP,
    last_seen_at      TIMESTAMP,
    avatar_path       VARCHAR(512),
    avatar_updated_at TIMESTAMP
);

CREATE TABLE conversations
(
    id              VARCHAR(36) PRIMARY KEY,
    type            VARCHAR(20) NOT NULL,
    name            VARCHAR(255),
    description     TEXT,
    owner_id        VARCHAR(36) NOT NULL REFERENCES users (id),
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    is_active       BOOLEAN     NOT NULL DEFAULT TRUE,
    last_message_at TIMESTAMP
);

CREATE TABLE conversation_participants
(
    id              BIGSERIAL PRIMARY KEY,
    conversation_id VARCHAR(36) NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    user_id         VARCHAR(36) NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL,
    joined_at       TIMESTAMP   NOT NULL DEFAULT NOW(),
    last_read_at    TIMESTAMP   NOT NULL DEFAULT NOW(),
    UNIQUE (conversation_id, user_id)
);

CREATE INDEX idx_participants_conversation
    ON conversation_participants (conversation_id);

CREATE INDEX idx_participants_user
    ON conversation_participants (user_id);

CREATE TABLE messages
(
    id              VARCHAR(36) PRIMARY KEY,
    conversation_id VARCHAR(36) NOT NULL REFERENCES conversations (id),
    sender_id       VARCHAR(36) NOT NULL REFERENCES users (id),
    content         TEXT        NOT NULL,
    type            VARCHAR(20) NOT NULL,
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW(),
    is_deleted      BOOLEAN     NOT NULL DEFAULT FALSE,
    reply_to_id     VARCHAR(36)
);

CREATE INDEX idx_messages_conversation_created ON messages (conversation_id, created_at DESC);
CREATE INDEX idx_messages_reply ON messages (reply_to_id);

CREATE TABLE outbox_events
(
    id           VARCHAR(36) PRIMARY KEY,
    aggregate_id VARCHAR(36) NOT NULL,
    event_type   VARCHAR(50) NOT NULL,
    payload      TEXT        NOT NULL,
    status       VARCHAR(20) NOT NULL,
    created_at   TIMESTAMP   NOT NULL DEFAULT NOW(),
    locked_until TIMESTAMP
);

CREATE INDEX idx_outbox_lease
    ON outbox_events (status, locked_until) WHERE status IN ('PENDING', 'IN_FLIGHT');

CREATE INDEX idx_outbox_done_created
    ON outbox_events (created_at) WHERE status = 'DONE';

CREATE TABLE attachments
(
    id              VARCHAR(36) PRIMARY KEY,
    message_id      VARCHAR(36) REFERENCES messages (id) ON DELETE CASCADE,
    conversation_id VARCHAR(64)  NOT NULL,
    uploader_id     VARCHAR(36)  NOT NULL REFERENCES users (id),
    file_name       VARCHAR(255) NOT NULL,
    content_type    VARCHAR(128) NOT NULL,
    size_bytes      BIGINT       NOT NULL,
    kind            VARCHAR(16)  NOT NULL,
    storage_path    VARCHAR(512) NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT now(),
    thumb_path      VARCHAR(512)
);

CREATE INDEX IF NOT EXISTS idx_attachments_message ON attachments(message_id);
CREATE INDEX IF NOT EXISTS idx_attachments_conversation ON attachments(conversation_id);