package com.citavex.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados del ciclo de vida de una cita.
 * <p>
 * Solo los estados activos ocupan la agenda del recurso; {@code CANCELADA} y
 * {@code NO_ASISTIO} liberan el hueco. Los mismos criterios están replicados
 * en el trigger de solapes de {@code schema.sql}.
 */
public enum EstadoCita {
    PROGRAMADA,
    CONFIRMADA,
    COMPLETADA,
    CANCELADA,
    NO_ASISTIO;

    private static final Set<EstadoCita> OCUPAN_AGENDA =
            EnumSet.of(PROGRAMADA, CONFIRMADA, COMPLETADA);

    /** @return {@code true} si una cita en este estado bloquea el recurso en su intervalo. */
    public boolean ocupaAgenda() {
        return OCUPAN_AGENDA.contains(this);
    }

    /**
     * Transiciones permitidas:
     * PROGRAMADA → CONFIRMADA | COMPLETADA | CANCELADA | NO_ASISTIO,
     * CONFIRMADA → COMPLETADA | CANCELADA | NO_ASISTIO.
     * Los estados finales (COMPLETADA, CANCELADA, NO_ASISTIO) no admiten cambios.
     */
    public boolean puedeTransicionarA(EstadoCita destino) {
        if (destino == null || destino == this) {
            return false;
        }
        return switch (this) {
            case PROGRAMADA -> true;
            case CONFIRMADA -> destino == COMPLETADA || destino == CANCELADA || destino == NO_ASISTIO;
            case COMPLETADA, CANCELADA, NO_ASISTIO -> false;
        };
    }
}
