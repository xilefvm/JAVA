package com.citavex.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Cita inmutable. Invariante: {@code fin} es estrictamente posterior a {@code inicio}.
 * La hora de fin la calcula el servicio (duración); la validación de solapes
 * corresponde a {@code CitaService}.
 */
public record Cita(
        Long id,
        long clienteId,
        long servicioId,
        long recursoId,
        LocalDateTime inicio,
        LocalDateTime fin,
        EstadoCita estado,
        String notas) {

    public Cita {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fin, "fin");
        Objects.requireNonNull(estado, "estado");
        if (!fin.isAfter(inicio)) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior al inicio");
        }
    }

    public Duration duracion() {
        return Duration.between(inicio, fin);
    }

    /** Dos citas del mismo recurso solapan si sus intervalos [inicio, fin) se cruzan. */
    public boolean solapaCon(Cita otra) {
        return recursoId == otra.recursoId
                && inicio.isBefore(otra.fin)
                && fin.isAfter(otra.inicio);
    }

    public Cita conEstado(EstadoCita nuevoEstado) {
        return new Cita(id, clienteId, servicioId, recursoId, inicio, fin, nuevoEstado, notas);
    }

    public Cita conId(long nuevoId) {
        return new Cita(nuevoId, clienteId, servicioId, recursoId, inicio, fin, estado, notas);
    }
}
