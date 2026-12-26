package com.toonlira.application.manga.outbox;

/**
 * Comando durável de limpeza MongoDB → PostgreSQL após exclusão de {@code Title} (DT-52, DT-72).
 */
public record TitleRelationalDeleteCommand(String titleId) {
    public static final String ROUTING_KEY = "crossdb.title.delete";
}
