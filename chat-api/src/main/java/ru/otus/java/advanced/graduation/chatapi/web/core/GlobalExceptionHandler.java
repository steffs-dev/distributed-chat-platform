package ru.otus.java.advanced.graduation.chatapi.web.core;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.AccessDeniedException;
import ru.otus.java.advanced.graduation.chatcommon.exceptions.UnauthorizedException;
import ru.otus.java.advanced.graduation.chatcommon.utils.TextTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Единый маппинг доменных исключений в HTTP-ответы вида {@code {"message": "..."}}.
 *
 * <p>Формат тела фиксирован: клиент читает поле {@code message}. Локальные
 * {@code @ExceptionHandler} в контроллерах имеют приоритет над этим advice —
 * их следует удалять при добавлении сюда аналога, иначе коды разъедутся.</p>
 *
 * <p>Catch-all по {@link Exception} намеренно отсутствует: он перехватил бы
 * Spring-овские 404/405/415 раньше {@code DefaultHandlerExceptionResolver}
 * и превратил их все в 500.</p>
 */
@Slf4j
@RestControllerAdvice
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GlobalExceptionHandler {

    TextTemplate textTemplate;

    /**
     * Некорректные аргументы запроса: длина логина, пустой файл, неподдерживаемый тип.
     *
     * @param e причина отказа
     * @return 400 с человекочитаемым сообщением
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }

    /**
     * Превышен лимит размера multipart-запроса.
     *
     * <p>Возникает при разборе запроса, ещё до выбора контроллера, поэтому
     * локальный обработчик в контроллере его не увидит — нужен именно advice.</p>
     *
     * @param e причина отказа
     * @return 413 с сообщением о лимите
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(Map.of("message", textTemplate.format("exception.file.multipart.too-big")));
    }

    /**
     * Прочие сбои разбора multipart: битая граница, неверный Content-Type.
     *
     * @param e причина отказа
     * @return 400 с сообщением
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, String>> badMultipart(MultipartException e) {
        return ResponseEntity.badRequest()
                .body(Map.of("message", textTemplate.getSimpleText(
                        "exception.file.read")));
    }

    /**
     * Аутентификация не пройдена: неверные учётные данные или негодный токен.
     *
     * @param e причина отказа
     * @return 401 — клиент сбрасывает сессию
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, String>> unauthorized(UnauthorizedException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", e.getMessage()));
    }

    /**
     * Личность установлена, но операция запрещена.
     *
     * @param e причина отказа
     * @return 403 — клиент показывает сообщение, сессию не сбрасывает
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> denied(AccessDeniedException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", e.getMessage()));
    }

    /**
     * Внутренний сбой, не зависящий от запроса: не удалось записать файл на диск.
     *
     * @param e причина сбоя
     * @return 500 с сообщением; детали пишутся в лог, а не в ответ
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> failed(IllegalStateException e) {
        log.error(textTemplate.getClassifiedText(getClass(),
                "request.processing.failed", TextTemplate.LogType.ERROR, e.getMessage()));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", e.getMessage()));
    }

    /**
     * Не прошло @Valid на @RequestBody: пустое имя группы, отсутствует собеседник.
     *
     * @param e результат биндинга со списком ошибок по полям
     * @return 400 с первым сообщением — клиент показывает его в тосте
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalidBody(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .filter(m -> m != null && !m.isBlank())
                .orElse(textTemplate.getSimpleText("exception.request.data.invalid"));
        Map<String, String> body = new HashMap<>();
        body.put("message", message);
        return ResponseEntity.badRequest().body(body);
    }

    /**
     * Тело не разбирается Jackson'ом: participantIds пришёл строкой вместо массива,
     * битый JSON.
     *
     * @param e причина отказа десериализации
     * @return 400 с сообщением
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> unreadableBody(HttpMessageNotReadableException e) {
        return ResponseEntity.badRequest()
                .body(Map.of("message",
                        textTemplate.getSimpleText("exception.request.format.invalid")));
    }
}