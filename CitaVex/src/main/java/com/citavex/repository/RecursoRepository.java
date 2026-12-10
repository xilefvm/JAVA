package com.citavex.repository;

import com.citavex.model.Recurso;

import java.util.List;
import java.util.Optional;

public interface RecursoRepository {

    Recurso guardar(Recurso recurso);

    Optional<Recurso> buscarPorId(long id);

    /** Todos los recursos, incluidos los desactivados (para editar). */
    List<Recurso> listar();

    /** Solo los recursos activos (para agendar). */
    List<Recurso> listarActivos();
}
