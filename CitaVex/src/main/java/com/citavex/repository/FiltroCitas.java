package com.citavex.repository;

import com.citavex.model.EstadoCita;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Criterios opcionales para buscar citas. Todos los campos nulos significan "sin filtro".
 * Las fechas son inclusivas: {@code desde} y {@code hasta} cubren días completos.
 */
public record FiltroCitas(
        LocalDate desde,
        LocalDate hasta,
        EstadoCita estado,
        Long recursoId,
        Long clienteId) {

    public static FiltroCitas dia(LocalDate dia) {
        return new FiltroCitas(dia, dia, null, null, null);
    }

    /** Inicio del rango (inclusivo), o {@code null} si no hay límite inferior. */
    LocalDateTime inicioDesde() {
        return desde == null ? null : desde.atStartOfDay();
    }

    /** Fin del rango (exclusivo): el día siguiente a {@code hasta} a medianoche. */
    LocalDateTime inicioHastaExclusivo() {
        return hasta == null ? null : hasta.plusDays(1).atStartOfDay();
    }
}
