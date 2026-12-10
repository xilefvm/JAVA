package com.citavex.repository;

import com.citavex.model.Servicio;

import java.util.List;
import java.util.Optional;

public interface ServicioRepository {

    Servicio guardar(Servicio servicio);

    Optional<Servicio> buscarPorId(long id);

    /** Todos los servicios, incluidos los desactivados (para editar). */
    List<Servicio> listar();

    /** Solo los servicios activos (para agendar). */
    List<Servicio> listarActivos();
}
