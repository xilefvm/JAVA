package com.citavex.repository;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Conversión de fechas y horas al formato de texto de la base de datos ('yyyy-MM-dd HH:mm'). */
final class FechaSql {

    static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private FechaSql() {
    }

    static String aTexto(LocalDateTime fecha) {
        return fecha.format(FORMATO);
    }

    static LocalDateTime desdeTexto(String texto) {
        return LocalDateTime.parse(texto, FORMATO);
    }
}
