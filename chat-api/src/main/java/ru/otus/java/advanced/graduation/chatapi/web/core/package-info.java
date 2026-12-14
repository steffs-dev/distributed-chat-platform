/**
 * Внутренняя реализация модуля {@code web}: сквозная конфигурация и обработка HTTP-запросов.
 *
 * <p>Пакет не входит в публичный API модуля (для него не объявлен {@code @NamedInterface}):
 * здесь расположены {@link WebConfig}, {@link UserActivityInterceptor},
 * {@link CurrentUserIdResolver} и {@link GlobalExceptionHandler}, которые подключаются
 * Spring-конфигурацией и используются только внутри HTTP-слоя.
 */
package ru.otus.java.advanced.graduation.chatapi.web.core;
