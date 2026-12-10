package com.citavex.repository;

import com.citavex.model.Cita;

/** Cita con los nombres de cliente, servicio y recurso, para mostrar en la agenda sin consultas extra. */
public record CitaDetalle(
        Cita cita,
        String clienteNombre,
        String servicioNombre,
        String recursoNombre) {
}
