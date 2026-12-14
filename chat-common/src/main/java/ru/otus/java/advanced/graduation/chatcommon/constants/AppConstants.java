package ru.otus.java.advanced.graduation.chatcommon.constants;

/**
 * Централизованные константы приложения чата.
 *
 * <p>Содержит вложенные классы с константами, сгруппированными по области применения:
 * заголовки HTTP, атрибуты аутентификации, настройки вложений, форматы файлов,
 * темы Kafka, команды сессий и значения по умолчанию.</p>
 */
public final class AppConstants {

    private AppConstants() {
    }

    /**
     * Константы заголовков HTTP-запросов.
     */
    public static class Headers {
        /**
         * Префикс схемы аутентификации Bearer.
         */
        public static final String BEARER_PREFIX = "Bearer";
    }

    /**
     * Константы атрибутов аутентификации в контексте безопасности.
     */
    public static class AuthAttributes {
        /**
         * Ключ атрибута с идентификатором текущего пользователя.
         */
        public static final String USER_ID = "chat.auth.userId";
    }

    /**
     * Константы для работы с вложениями.
     */
    public static class Attachments {
        /**
         * Суффикс имени файла миниатюры изображения.
         */
        public static final String THUMB_END = "_thumb.jpg";
        /**
         * Значение заголовка Cache-Control для миниатюр.
         */
        public static final String THUMB_CACHE_AGE = "private, max-age=604800";
        /**
         * Значение заголовка Cache-Control для вложений.
         */
        public static final String ATTACHMENT_CACHE_AGE = "private, max-age=86400";
    }

    /**
     * Константы форматов файлов.
     */
    public static class FileFormats {
        /**
         * Расширение файла JPEG.
         */
        public static final String JPG = "jpg";
    }

    /**
     * Константы тем Kafka для событий сообщений.
     */
    public static class ConversationTopics {
        /**
         * Тема создания новой беседы.
         */
        public static final String NEW_CONVERSATION_TOPIC = "chat.new-conversation";
        /**
         * Тема входящих сообщений.
         */
        public static final String NEW_MESSAGE_TOPIC = "chat.messages.incoming";
        /**
         * Тема с буфером повторной доставки для входящих сообщений.
         */
        public static final String NEW_MESSAGE_TOPIC_DLT = NEW_MESSAGE_TOPIC + ".DLT";
        /**
         * Тема удалённых сообщений.
         */
        public static final String DELETED_MESSAGE_TOPIC = "chat.messages.deleted";
        /**
         * Тема отклонённых сообщений.
         */
        public static final String REJECTED_MESSAGE_TOPIC = "chat.messages.rejected";
        /**
         * Тема исходящих сообщений.
         */
        public static final String OUTBOUND_MESSAGE_TOPIC = "chat.messages.outbound";
    }

    /**
     * Константы команд управления сессиями.
     */
    public static class SessionCommands {
        /**
         * Команда принудительного завершения сессии в Redis Pub/Sub.
         */
        public static final String TERMINATE = "session:terminate";
    }

    /**
     * Значения по умолчанию для различных сущностей системы.
     */
    public static class Defaults {
        /**
         * Лимит сообщений в истории по умолчанию (строка).
         */
        public static final String HISTORY_LIMIT = "50";
        /**
         * Лимит сообщений в истории по умолчанию (число).
         */
        public static final int HISTORY_LIMIT_INT = 50;
        /**
         * Идентификатор системного чата.
         */
        public static final String SYSTEM_CHAT_ID = "conv-1";
        /**
         * Название личного чата.
         */
        public static final String PRIVATE_CHAT_NAME = "Личный чат";
        /**
         * Заглушка для неизвестного собеседника.
         */
        public static final String UNKNOWN_NAME = "Неизвестный собеседник";
        /**
         * Идентификатор группы потребителей Kafka для chat-api.
         */
        public static final String KAFKA_CHAT_API_GROUP_ID = "chat-api";
        /**
         * Количество партиций для входящих сообщений.
         */
        public static final int INCOMING_MESSAGES_PARTITIONS = 3;
        /**
         * Количество реплик по умолчанию.
         */
        public static final int DEFAULT_REPLICAS = 1;
    }
}
