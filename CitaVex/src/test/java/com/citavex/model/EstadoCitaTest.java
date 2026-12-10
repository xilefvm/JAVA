package com.citavex.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstadoCitaTest {

    @Test
    @DisplayName("Solo los estados activos ocupan agenda")
    void ocupaAgenda() {
        assertTrue(EstadoCita.PROGRAMADA.ocupaAgenda());
        assertTrue(EstadoCita.CONFIRMADA.ocupaAgenda());
        assertTrue(EstadoCita.COMPLETADA.ocupaAgenda());
        assertFalse(EstadoCita.CANCELADA.ocupaAgenda());
        assertFalse(EstadoCita.NO_ASISTIO.ocupaAgenda());
    }

    @Test
    @DisplayName("Desde PROGRAMADA se puede pasar a cualquier estado distinto")
    void desdeProgramada() {
        assertTrue(EstadoCita.PROGRAMADA.puedeTransicionarA(EstadoCita.CONFIRMADA));
        assertTrue(EstadoCita.PROGRAMADA.puedeTransicionarA(EstadoCita.COMPLETADA));
        assertTrue(EstadoCita.PROGRAMADA.puedeTransicionarA(EstadoCita.CANCELADA));
        assertTrue(EstadoCita.PROGRAMADA.puedeTransicionarA(EstadoCita.NO_ASISTIO));
    }

    @Test
    @DisplayName("Desde CONFIRMADA no se puede volver a PROGRAMADA")
    void confirmadaNoVuelveAProgramada() {
        assertFalse(EstadoCita.CONFIRMADA.puedeTransicionarA(EstadoCita.PROGRAMADA));
        assertTrue(EstadoCita.CONFIRMADA.puedeTransicionarA(EstadoCita.COMPLETADA));
        assertTrue(EstadoCita.CONFIRMADA.puedeTransicionarA(EstadoCita.CANCELADA));
        assertTrue(EstadoCita.CONFIRMADA.puedeTransicionarA(EstadoCita.NO_ASISTIO));
    }

    @Test
    @DisplayName("Los estados finales no admiten cambios")
    void estadosFinales() {
        for (EstadoCita final_ : new EstadoCita[]{EstadoCita.COMPLETADA, EstadoCita.CANCELADA, EstadoCita.NO_ASISTIO}) {
            for (EstadoCita destino : EstadoCita.values()) {
                assertFalse(final_.puedeTransicionarA(destino), final_ + " -> " + destino);
            }
        }
    }

    @Test
    @DisplayName("No se admite transición a sí mismo ni a null")
    void rechazaMismoEstadoYNull() {
        assertFalse(EstadoCita.PROGRAMADA.puedeTransicionarA(EstadoCita.PROGRAMADA));
        assertFalse(EstadoCita.PROGRAMADA.puedeTransicionarA(null));
    }
}
