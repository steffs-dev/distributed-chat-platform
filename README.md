# 🌐 Distributed Chat Platform

[![codecov](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/initial-project/graph/badge.svg)](https://codecov.io/gh/steffs-dev/distributed-chat-platform)

<!-- Раскомментировать после мержа PR и заменить строки выше:
[![build](https://github.com/steffs-dev/distributed-chat-platform/actions/workflows/build.yml/badge.svg)](https://github.com/steffs-dev/distributed-chat-platform/actions/workflows/build.yml)
[![codecov](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/main/graph/badge.svg)](https://codecov.io/gh/steffs-dev/distributed-chat-platform)
-->

Распределённая чат-платформа: модульный монолит на Spring Boot 3, WebSocket-шлюз на WebFlux,
Kafka как транспорт и паттерн **Transactional Outbox** для гарантированной доставки.

## ✨ Возможности

- 🔐 **Аутентификация:** регистрация и вход, JWT (HS256, TTL 24 ч), пароли — BCrypt
- 💬 **Типы чатов:** системный `BROADCAST` (пишут только администраторы), личные `PRIVATE` (два пользователя), групповые `GROUP`
- ⚡ **Real-time:** WebSocket через отдельный шлюз; путь сообщения `gateway → Kafka → api → outbox → worker → Kafka → gateway → WS`
- ↩️ **Ответы и цитаты:** превью родителя с миниатюрой, переход к оригиналу, отметка «Сообщение удалено»
- 📎 **Вложения:** изображения, PDF, TXT/CSV, ZIP, Office; превью 264×180, лимиты 20 МБ / 25 МБ на запрос
- 🖼 **Аватарки:** квадрат 256×256, `ETag` по времени обновления и ответы `304 Not Modified`
- 🗑 **Удаление «у всех»:** soft-delete, право удалять у отправителя и администратора; событие уходит всем участникам
- 👑 **Админ-панель:** список пользователей, кик сессии (`KICK`), бан/разбан (`BAN`), последняя активность, статистика
- 🟢 **Presence:** `last_seen_at` с троттлингом раз в минуту
- 😀 **Клиент:** тёмная тема, панель эмодзи, вставка из буфера
- 🛡 **Отказоустойчивость:** DLT для битых сообщений, топик отказов, ночная ретенция журналов
- 🗄 **База данных:** PostgreSQL 16 + Flyway, схема и сиды применяются при старте

## 🛠 Стек технологий

| Компонент | Технологии |
| --- | --- |
| **Язык / сборка** | Java 21, Maven 3.10 |
| **Backend** | Spring Boot 3.3.5, Spring MVC (Tomcat + **виртуальные потоки**), Spring WebFlux (Netty), Spring Data JDBC, Lombok |
| **Модульность** | Spring Modulith 1.2.5 — границы модулей, Event Publication Registry |
| **Мессенджинг** | Spring Kafka 3.2.4 |
| **Кэш / Pub-Sub** | Redis 7 |
| **База данных** | PostgreSQL 16, JDBC, HikariCP, Flyway 10.10 |
| **Безопасность** | jjwt 0.12.3, Spring Security Crypto (BCrypt), собственный `HandlerMethodArgumentResolver` |
| **Frontend** | HTML5, CSS3, Vanilla JS, WebSocket, Fetch/XHR, IntersectionObserver |
| **Тесты** | JUnit 5, Mockito, AssertJ, Awaitility, Testcontainers 1.21, ArchUnit 1.3, JaCoCo 0.8.12 |

## 📐 Архитектура проекта

Четыре независимых процесса и один библиотечный модуль:

```text
Браузер ──WS──► chat-gateway :8082 ──► Kafka: chat.messages.incoming
   │                                            │
   │                                            ▼
   └──REST──► chat-api :8081 ◄────────── IncomingMessageConsumer
                  │                             │
                  │                    INSERT messages + outbox_events
                  │                    (одна транзакция)
                  ▼                             │
             PostgreSQL ◄────── chat-worker :8083 (аренда, SKIP LOCKED)
                  │                             │
                  │                             ▼
                  │                    Kafka: chat.messages.outbound
                  │                             │
                  └── Redis Pub/Sub ──► chat-gateway ──WS──► получатели
```

| Модуль | Порт | Роль |
| --- | --- | --- |
| chat-common | — | библиотека: DTO, события, enum'ы, JWT, `TextTemplate`, `JsonUtil`, контракты |
| chat-api | 8081 | модульный монолит: REST, история, вложения, пользователи, админка, запись в outbox |
| chat-gateway | 8082 | WebSocket-сессии, приём команд, доставка событий, дедупликация |
| chat-worker | 8083 | вычитывает outbox и публикует в Kafka, ночная очистка |
| chat-e2e | — | сквозные тесты по HTTP/WS против живых процессов |

### Модули внутри `chat-api` (Spring Modulith)

`admin` · `config` · `controller` · `conversation` · `kafka` · `message` · `outbox` · `storage` · `user` · `web`

Обращение к внутренностям чужого модуля ломает сборку — границы проверяет `ModulithStructureTest`.
Публичные контракты объявлены именованными интерфейсами: `message.api`, `user.api`, `storage.api`,
`conversation-api`, `config.props`.

### Ключевые решения

| Решение | Обоснование |
| --- | --- |
| **Transactional Outbox** | `INSERT messages` и `INSERT outbox_events` в одной транзакции (`@EventListener`, не `AFTER_COMMIT`): сообщение не может сохраниться, но не дойти |
| **Уникальная consumer-группа на инстанс шлюза** | fan-out: событие получают все шлюзы, доставляет только тот, у кого есть локальная сессия |
| **Дедупликация в Redis** | ключ `delivered:{messageId}:{userId}`, TTL 1 ч — защита от повторной доставки |
| **`last_seen_at` вместо Redis presence** | одно поле в БД вместо ключей с TTL и рассинхрона при падении шлюза |
| **Spring Data JDBC, не JPA** | явный SQL, предсказуемые запросы |
| **Виртуальные потоки в `chat-api`** | `spring.threads.virtual.enabled: true`. Каждый HTTP-запрос обслуживается виртуальным потоком вместо платформенного — блокирующие вызовы JDBC и файловых операций (attachment, avatar) перестают «съедать» потоки Tomcat'а. При 200 конкурентных запросах это ~200 виртуальных потоков по ~1 КБ вместо 200 платформенных по ~1 МБ стека. Не отменяет пул HikariCP — соединения с БД всё ещё ограничены `maximum-pool-size` |
| **401 vs 403** | `UnauthorizedException` → 401 (сброс сессии), `AccessDeniedException` → 403 (тост, сессия жива) |

## 📁 Структура репозитория

```text
.
├── .github/workflows/build.yml   # CI: verify + публикация покрытия
├── chat-common/                  # общие контракты (без Spring Boot приложения)
├── chat-api/                     # REST + домен + outbox + static/index.html
│   └── src/main/resources/
│       ├── db/migration/         # V1 схема, V2 сиды, V3 реестр Modulith
│       └── static/index.html     # UI
├── chat-gateway/                 # WebSocket + Kafka consumers
├── chat-worker/                  # outbox relay
├── chat-e2e/                     # сквозные тесты (@Tag("e2e"))
├── secrets/secrets.example.yaml
├── codecov.yml                   # флаги, компоненты, пороги покрытия
├── docker-compose.yml            # postgres, redis, kafka (+ kafdrop profile)
└── pom.xml
```

## ⚙️ Конфигурация

Приложения читают секреты через `spring.config.import` из рабочего каталога:

| Файл | Назначение |
| --- | --- |
| `secrets/secrets.yaml` | пароль БД, ключ подписи JWT. **В git не попадает** |
| `secrets/secrets.example.yaml` | шаблон, копируется при развёртывании |
| `.env` | переменные для `docker compose` (порты, пароль PostgreSQL) |
| `*/src/main/resources/application.yaml` | порты, пулы, Kafka, вложения, валидация, ретенция |
| `spring.threads.virtual.enabled` | `chat-api` — включает виртуальные потоки для Tomcat (JDK 21). `chat-gateway` использует WebFlux/Netty, ему это не нужно |

Минимальный `secrets/secrets.yaml`:

```yaml
spring:
  datasource:
    username: postgres
    password: postgres
chat:
  security:
    jwt:
      secret: замените-на-случайную-строку-не-короче-32-байт
```

> ⚠️ Ключ `chat.security.jwt.secret` **обязан совпадать** в `chat-api` и `chat-gateway`:
> первый выпускает токены, второй проверяет подпись. При расхождении REST работает,
> а WebSocket закрывается сразу. Значения по умолчанию нет — без секрета контекст не поднимется.

Основные группы настроек:

| Префикс | Что настраивает |
| --- | --- |
| `chat.security.jwt` | ключ подписи, время жизни токена |
| `chat.attachments` | корень хранилища, лимиты, разрешённые MIME, размеры превью и аватара |
| `chat.validation` | границы логина, пароля, никнейма, длины сообщения |
| `chat.retention` | срок хранения завершённых публикаций, cron чистки |
| `chat.worker.retention` | размер пачки, аренда, срок хранения `DONE`, cron |
| `gateway.instance-id` | идентификатор шлюза (по умолчанию случайный UUID) |

Переменные окружения перекрывают YAML: `DB_URL`, `REDIS_HOST`, `KAFKA_SERVERS`, `SERVER_PORT`,
`GATEWAY_INSTANCE_ID`, `CHAT_SECURITY_JWT_SECRET`. Поддерживается Docker secrets через `configtree:/run/secrets/`.

## 🚀 Быстрый старт

### 1. Инфраструктура

```powershell
Copy-Item secrets/secrets.example.yaml secrets/secrets.yaml   # затем отредактируйте
docker compose up -d --wait
```

Поднимутся PostgreSQL (`localhost:5433`), Redis (`6379`), Kafka (`9092`).

### 2. Сборка

```powershell
.\mvnw.cmd clean install -DskipTests
```

### 3. Запуск — три терминала, **каждый из корня проекта**

```powershell
java -jar chat-api/target/chat-api-0.0.1-SNAPSHOT.jar           # :8081 — Flyway + топики
java -jar chat-worker/target/chat-worker-0.0.1-SNAPSHOT.jar     # :8083 — relay
java -jar chat-gateway/target/chat-gateway-0.0.1-SNAPSHOT.jar   # :8082 — WebSocket
```

Откройте `http://localhost:8081` — клиент отдаётся самим `chat-api`.
Учётная запись с ролью `ADMIN` внесена из сида и добавлена в системный чат `conv-1`.

### 4. Проверка готовности

```powershell
Test-NetConnection localhost -Port 8081 | Select-Object TcpTestSucceeded
Test-NetConnection localhost -Port 8082 | Select-Object TcpTestSucceeded
docker exec -it chat-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --list
```

### 5. Наблюдаемость (опционально)

Web UI для просмотра топиков, consumer lag и сообщений:

```powershell
docker compose up -d kafdrop
# → http://localhost:9000
```

Контейнер подключается к внутреннему listener'у `kafka:29092` — тот же, что и остальные сервисы.

## 🔌 Интерфейсы

### REST (`chat-api`, префикс `/api/v1`)

| Метод | Путь | Назначение |
| --- | --- | --- |
| POST | `/auth/register`, `/auth/login` | регистрация, вход → JWT |
| GET | `/conversations` | список чатов пользователя |
| POST | `/conversations/private` | приватный чат `{targetUserId}` |
| POST | `/conversations/group` | группа `{groupName, participantIds}` |
| GET | `/conversations/{id}/messages?limit=` | история (только участник), `limit` ∈ [1, 50] |
| DELETE | `/messages/{id}` | удалить у всех (отправитель или админ) |
| POST | `/attachments` | multipart: `conversationId`, `caption`, `replyToId`, `file` |
| GET | `/attachments/{id}`, `/attachments/{id}/thumb` | оригинал и превью |
| GET | `/users/search?query=` | поиск по логину/никнейму |
| PATCH | `/users/me/nickname` | сменить никнейм |
| POST | `/users/me/avatar` | загрузить аватар |
| GET | `/users/{id}/avatar` | аватарка владельца |
| GET | `/admin/users` | все пользователи, включая деактивированных |
| PATCH | `/admin/users/{id}/kick\|deactivate\|activate` | модерация |

Ошибки в едином формате `{"message": "..."}`: `400` валидация, `401` аутентификация,
`403` права, `404` не найдено, `413` размер, `500` внутренний сбой.

### WebSocket (`chat-gateway`)

```text
ws://localhost:8082/ws/chat?token=<JWT>
```

Токен в query, а не в заголовке: браузерный `WebSocket` API не умеет задавать заголовки.

- Клиент → сервер: `{messageId, conversationId, content, replyToId}`
- Сервер → клиент: `MessageDto`, либо `{type: MESSAGE_DELETED | MESSAGE_REJECTED | SESSION_TERMINATED}`,
  либо уведомление о новом чате.

### Топики Kafka

| Топик | Партиций | Направление |
| --- | --- | --- |
| `chat.messages.incoming` | 3 | gateway → api |
| `chat.messages.incoming.DLT` | 3 | api (битые/невалидные) |
| `chat.messages.outbound` | 3 | worker → gateway |
| `chat.messages.deleted` | 3 | api → gateway |
| `chat.messages.rejected` | 3 | api → gateway (отказ в правах) |
| `chat.new-conversation` | 3 | api → gateway |

DLT обязан иметь столько же партиций, сколько источник: `DeadLetterPublishingRecoverer`
шлёт в ту же партицию, что и оригинал.

### Redis

| Ключ / канал | Назначение |
| --- | --- |
| `session:terminate` (Pub/Sub) | принудительное завершение сессии при кике/бане |
| `delivered:{messageId}:{userId}` | дедупликация доставки, TTL 1 ч |

## 🧪 Тестирование

~300 тестов в семи категориях:

| Категория | Инструменты | Что проверяет |
| --- | --- | --- |
| Unit | Mockito | права удаления, JWT, санитизация имён, геометрия превью, фильтры участников, `TextTemplate`, `JsonUtil` |
| Web-слой | `@WebMvcTest`, MockMvc | коды ответов, IDOR истории, границы валидации, `ETag`/`304`, `GlobalExceptionHandler` |
| Репозитории | Testcontainers PostgreSQL | `reply_to_id` в выборке, идемпотентность, аренда, `SKIP LOCKED` |
| Структура | Spring Modulith, ArchUnit | границы модулей, запрет field-injection, контроллер ≠ репозиторий |
| Конфигурация | `ApplicationContextRunner` | привязка ключей, отказ при невалидных значениях |
| Контракты | Jackson round-trip | совместимость событий, толерантность к неизвестным полям |
| Сквозные | Testcontainers Kafka + живой стенд | Kafka → api → outbox, полный путь до WS получателя |

```powershell
.\mvnw.cmd clean verify                                     # всё кроме e2e
.\mvnw.cmd test -pl chat-api -Dtest=ModulithStructureTest   # только границы модулей
```

E2E отключены по умолчанию (`excludedGroups=e2e` и `skipE2E=true`) — им нужны поднятые процессы:

```powershell
.\mvnw.cmd test -pl chat-e2e -DskipTests=false -DskipE2E=false -Dtest.excludedGroups= -Dgroups=e2e
```

## 📊 Покрытие кода

Локальный отчёт JaCoCo (`mvnw clean verify` → `target/site/jacoco/index.html`):

| Метрика | Покрытие | Покрыто / всего | Не покрыто |
| --- | --- | --- | --- |
| **Инструкции байткода** | **94,1 %** | ~5531 / 5877 | ~346 |
| **Ветвления** | **82,9 %** | ~282 / 340 | ~58 |
| **Строки** | **95,3 %** | ~1174 / 1232 | ~58 |

Цифры соответствуют последнему локальному `clean verify`. Codecov пересчитывает их
независимо из XML-отчётов по каждому флагу — см. следующую таблицу.

Из расчёта исключены DTO, enum'ы, константы, `*Properties` и `*Application`, а также модуль
`chat-e2e` — метрики отражают бизнес-логику, а не сгенерированный Lombok-код.
Те же исключения продублированы в `codecov.yml` (`ignore`). Локально JaCoCo дополнительно
исключает часть `*Config`, поэтому локальные цифры могут незначительно отличаться от CI.

## 📈 Покрытие в CI (Codecov)

Каждый модуль загружается отдельным флагом (`flags:` в `codecov.yml`). Пока код живёт в открытом PR,
бейджи смотрят на ветку `initial-project` — именно туда привязаны аплоады покрытия.

| Модуль | Флаг | Компонент | Порог (`codecov.yml`) | Бейдж |
| --- | --- | --- | --- | --- |
| chat-api | chat-api | api | **80 %** | ![api](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/initial-project/graph/badge.svg?flag=chat-api) |
| chat-gateway | chat-gateway | gateway | **80 %** | ![gw](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/initial-project/graph/badge.svg?flag=chat-gateway) |
| chat-worker | chat-worker | worker | **80 %** | ![worker](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/initial-project/graph/badge.svg?flag=chat-worker) |
| chat-common | chat-common | common | — | ![common](https://codecov.io/gh/steffs-dev/distributed-chat-platform/branch/initial-project/graph/badge.svg?flag=chat-common) |

<!-- После мержа PR изменить ветку в таблице выше на main-->


**Правила, заданные в `codecov.yml`:**

- `require_ci_to_pass: true` — Codecov не считает статус, пока CI не зелёный.
- `notify.after_n_builds: 4` — статусы и комментарий постятся только после всех четырёх flag-аплоадов.
- `project.default: target: auto, threshold: 1%` — общий процент не должен падать более чем на 1 п.п. относительно базы сравнения.
- `project.api.target: 80%`, `project.gateway.target: 80%`, `project.worker.target: 80%` — жёсткие пороги для ключевых модулей.
- `patch.default: target: 80%` — каждый PR должен покрывать не менее 80 % новых/изменённых строк.
- `carryforward: true` для всех флагов — покрытие модуля не обнуляется, если в коммите он не менялся.
- `comment.layout: reach, diff, flags, components, files, footer` — в комментарии к PR видны общий процент, диф, разбивка по флагам и компонентам.

> ℹ️ Прогоны `pull_request` привязывают покрытие к head-ветке PR, поэтому бейджи ветки `main`
> читаются как `unknown`, пока в `main` не было успешного прогона `build.yml` (push-триггер).
> После мержа PR замените в URL бейджей `initial-project` на `main` и раскомментируйте build-бейдж
> в шапке. GitHub кэширует картинки бейджей (camo) на несколько минут.

## 🎯 Локальные пороги по модулям

Дополнительно к порогам Codecov, целевые значения по модулям (по последнему прогону):

| Модуль | Строки | Ветки | Инструкции | Статус |
| --- | --- | --- | --- | --- |
| chat-common | ~96 % | 100 % | ~95 % | 🟢 в норме |
| chat-worker | 100 % | 100 % | 100 % | 🟢 в норме |
| chat-api | ~94 % | ~80 % | ~92 % | 🟢 строки > 85 %; ветки ниже цели 90 % |
| chat-gateway | ~99 % | ~92 % | ~97 % | 🟢 выше порога 75 % |
| **Aggregate** | **~95,3 %** | **~82,9 %** | **~94,1 %** | 🟢 |

Разрыв между строками (95,3 %) и ветвлениями (82,9 %) — непройденные альтернативные пути:
обработчики редких ошибок ввода-вывода, границы `null` и пустых коллекций.
Цель — довести ветвления до 90 %+ (см. Roadmap).

## 🚀 Нагрузочное тестирование

Тестирование проводилось на одной машине (16 vCPU, 16 GB RAM), все компоненты локально (PostgreSQL/Redis/Kafka в Docker).
Инструменты: [hey](https://github.com/rakyll/hey) для быстрых замеров, [Gatling](https://gatling.io/) для сложных сценариев (Java DSL).

### Сводная таблица результатов

| # | Сценарий | Инструмент | Профиль | RPS | p50 | p99 | Ошибки |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Framework baseline** (404) | hey | 20 воркеров × 30с | **7 615** | 2.6 мс | 5.5 мс | 0% |
| 2 | **Auth** `/api/v1/auth/login` | hey | 20 воркеров × 30с | **193** | 100 мс | 177 мс | 0% |
| 3 | **History** `/api/v1/conversations/conv-1/messages` | hey | 50 воркеров × 30с | **3 613** | 13 мс | 29 мс | 0% |
| 4 | **REST flow** (login → conversations → history) | Gatling | 50 users/сек × 60с | **123** | 7 мс | 101 мс | 0% |
| 5 | **WS concurrency** (2000 соединений) | Gatling | ramp 2000 / 20с | **1 222** | 0 мс | 254 мс | 0% |
| 6 | **WS E2E Outbound** (100 клиентов, 100 сообщений) | Gatling | atOnce 100 / 25с | **~10** | — | ~2 000 мс | 0% |
| 7 | **Stress test** (500 users/сек) | Gatling | ramp 10→500 users/сек | **~300** | — | **>30 000 мс** | **~8 000** |

### 🔬 Бенчмарк: чистый оверхед фреймворка

Случайный запрос на несуществующий эндпоинт (`/auth/logincd`) даёт потолок HTTP-инфраструктуры Spring MVC:
**7 615 RPS**, p50 = 2.6 мс, p99 = 5.5 мс, 228 478 запросов за 30 секунд, 100% ответов `404`.

**Из чего складывается время запроса:**

| Сценарий | Время | Инфраструктура | Бизнес-логика |
| --- | --- | --- | --- |
| 404 (нет логики) | 2.6 мс | **100%** | 0% |
| Auth (BCrypt + DB) | 103 мс | 2.6 мс (**2.5%**) | 100.4 мс (**97.5%**) |
| History (DB JOIN) | 13.8 мс | 2.6 мс (**19%**) | 11.2 мс (**81%**) |

### ⚡ Оптимизация: паттерн «Fast DB, Slow CPU»

При первом прогоне `ChatPlatformSimulation` с профилем 100 users/сек сервер возвращал `500 Internal Server Error`
при пиковой нагрузке. Причина: метод `UserServiceImpl.login` был аннотирован `@Transactional`, из-за чего поток
удерживал соединение с БД **на всё время BCrypt-хеширования** (~100 мс). Пул из 20 соединений HikariCP мог
обрабатывать только ~200 RPS.

**Решение:** убран `@Transactional`, `SELECT` выполняется за 2 мс и сразу отпускает соединение, BCrypt выполняется
вне транзакции. HikariCP увеличен до 30 соединений.

**До / после:**

| Метрика | До оптимизации | После оптимизации |
| --- | --- | --- |
| Auth RPS | 161 | **193** |
| 500-е ошибки при 100 users/сек | 952 | **0** |
| Время удержания соединения | 100 мс | **2-5 мс** |

**Что осталось:** после оптимизации узким местом стал **CPU** из-за BCrypt.
HTTP-инфраструктура (Tomcat, виртуальные потоки) занимает всего **2.6 мс
из 103 мс (2.5%)** — её оптимизация даст **менее 3%** прироста. Для
дальнейшего роста нужны **горизонтальное масштабирование `chat-api`**
или **уменьшение раундов BCrypt** (с компромиссом по безопасности).

### 🏆 WS Outbound E2E: полный цикл Transactional Outbox

Самый комплексный тест. Создаётся групповой чат `Boss` + 100 участников, 100 WebSocket-клиентов подключаются
с разгоном 10 секунд, `Boss` отправляет 100 сообщений с паузой 50 мс. Каждый слушатель ждёт первое входящее
сообщение через `.await(30).on(...)`.

**Проверяемая цепочка:**

```text
Boss → WS Gateway → Kafka(incoming) → chat-api →
INSERT messages + outbox_events (одна транзакция) →
chat-worker → Kafka(outbound) → chat-gateway → 100 клиентов
```

**Результат:**

| Метрика | Значение |
| --- | --- |
| Login Receiver | 100/100 OK |
| Connect Receiver | 100/100 OK |
| Send Message (Boss) | 100/100 OK |
| **Outbound received** | **100/100 OK** |
| Close Receiver | 100/100 OK |
| **Всего** | **503 запроса, 0 ошибок** |
| Assertion (>95% успех) | **PASS (100%)** |

**Вывод:** 100 сообщений от одного отправителя прошли через всю распределённую систему и были доставлены
всем 100 WebSocket-клиентам за отведённое время. Ни одной потери, ни одной ошибки. Паттерн Transactional
Outbox работает под нагрузкой end-to-end.

### 🚨 Точка отказа (Breaking Point)

Стресс-тест с разгоном 10 → 500 users/сек (около 1500 RPS суммарно) показал деградацию:

- **При ~300 RPS:** сервер начинает возвращать `500 Internal Server Error` (исчерпание CPU на BCrypt, переполнение accept-queue Netty, таймауты HikariCP).
- **При ~400 RPS:** клиент Gatling исчерпывает TCP-порты (`Connection refused`, `Address already in use`).
- **Каскад ошибок:** логин падает → JWT нет → 66 000 запросов к истории падают с `No attribute named 'jwt' is defined`.

**Итоговые метрики отказа:**

| Метрика | Значение |
| --- | --- |
| Всего запросов | 185 492 |
| OK / KO | 57.7% / **42.3%** |
| p95 response time | **30.8 секунд** |
| p99 response time | 39.3 секунд |
| Пиковое число активных пользователей | ~10 000 |
| Основная ошибка | `status.find.is(200), but actually found 500` |

**Классификация узких мест по типу:**

| Узел | Bottleneck | Метрика | Предел |
| --- | --- | --- | --- |
| `chat-api` auth | CPU (BCrypt) | 16 vCPU × 1000 мс / 100 мс | **~200 RPS** |
| `chat-api` history | HikariCP + JOIN | 30 conns / 13 мс | **~3 500 RPS** |
| `chat-gateway` WS | Netty event loop | 2 000 соединений | **~1 200 RPS** |
| `chat-worker` outbox | fixedDelay=1000 | 50 событий/сек | **50 событий/сек** |

## 🩺 Наблюдаемость

Kafdrop подключается к INTERNAL-листенеру (`kafka:29092`, **не** `localhost:9092`):

```yaml
  kafdrop:
    image: obsidiandynamics/kafdrop:latest
    container_name: chat-kafdrop
    ports:
      - "9000:9000"                     # UI будет доступен на http://localhost:9000
    environment:
      KAFKA_BROKERCONNECT: kafka:29092  # ВНУТРЕННИЙ listener, не localhost:9092!
      JVM_OPTS: "-Xms32M -Xmx128M"
    depends_on:
      kafka:
        condition: service_healthy
```

Запуск: `docker compose up -d kafdrop` → `http://localhost:9000`.

### DLT и повторы

- `DefaultErrorHandler` настроен на **3 ретрая** (1с → 2с → 4с) с последующей публикацией
  в `chat.messages.incoming.DLT` через `DeadLetterPublishingRecoverer`. После успешной отправки
  offset коммитится — сообщение не блокирует партицию.
- `DeserializationException` (битый JSON) — **сразу** в DLT, без ретраев.
- `IllegalArgumentException` (валидация) — **сразу** в DLT.
- `AccessDeniedException` — **retryable**.
- Любая другая ошибка — 3 ретрая, затем DLT.

DLT обязан иметь столько же партиций, сколько источник, иначе `KafkaTemplate.send`
вернёт `UNKNOWN_PARTITION` и offset не закоммитится — получится бесконечный цикл.
Топик объявлен явно через `NewTopic` bean с `partitions=3`.

## 🚧 Roadmap

### Функциональность

- 🔑 **Изменение пароля** зарегистрированного пользователя
- ✏️ **Редактирование сообщений** и переименование группы
- 🔔 **Push-уведомления** для неактивной вкладки

### Производительность

- 📄 **Пагинация истории:** отдаётся последние N без «загрузить ещё»
- ✅ **Статус прочтения:** счётчик непрочитанных живёт только в памяти клиента, серверное `last_read_at` не используется

### Тесты и покрытие

- 🎯 **Поднять покрытие до 95 %+** — по всем направлениям

## 📄 Лицензия

Учебный проект, выполненный в рамках курса **OTUS Java Advanced**.
