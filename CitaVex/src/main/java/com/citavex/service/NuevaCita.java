package com.citavex.service;

import java.time.LocalDateTime;

/** Datos para agendar una cita. La hora de fin no se recibe: la calcula el servicio. */
public record NuevaCita(
        long clienteId,
        long servicioId,
        long recursoId,
        LocalDateTime inicio,
        String notas) {
}
