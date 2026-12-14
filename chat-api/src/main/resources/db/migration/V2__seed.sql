INSERT INTO users (id, login, nickname, password_hash, role)
VALUES ('u1', 'Boss', 'Повелитель',
        '$2a$10$N6/JSiKIFtVAyZlM9iQTQOI1IXbE8cjXYZJCzhQKDFM55wI9Z//Tq',   -- Хэш для "pass"
        'ADMIN')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO conversations (id, type, name, owner_id)
VALUES ('conv-1', 'BROADCAST', 'Системные сообщения', 'u1')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO conversation_participants (conversation_id, user_id, role)
VALUES ('conv-1', 'u1', 'OWNER')
    ON CONFLICT (conversation_id, user_id) DO NOTHING;