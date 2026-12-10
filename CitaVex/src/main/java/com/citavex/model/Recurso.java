package com.citavex.model;

/** Profesional, box o sillón sobre el que se asignan las citas. */
public record Recurso(
        Long id,
        String nombre,
        TipoRecurso tipo,
        boolean activo) {
}
