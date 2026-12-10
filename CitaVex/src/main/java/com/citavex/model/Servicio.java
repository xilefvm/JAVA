package com.citavex.model;

import java.math.BigDecimal;

/** Servicio o tratamiento ofrecido. La duración determina la hora de fin de la cita. */
public record Servicio(
        Long id,
        String nombre,
        int duracionMinutos,
        BigDecimal precioBase,
        String categoria,
        boolean activo) {
}
