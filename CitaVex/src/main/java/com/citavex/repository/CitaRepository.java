package com.citavex.repository;

import com.citavex.model.Cita;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CitaRepository {

    Cita insertar(Cita cita);

    void actualizar(Cita cita);

    Optional<Cita> buscarPorId(long id);

    /** Citas con nombres de cliente, servicio y recurso, ordenadas por inicio. */
    List<CitaDetalle> buscar(FiltroCitas filtro);

    /**
     * Citas activas (que ocupan agenda) del recurso cuyo intervalo cruza [inicio, fin).
     * Se excluye {@code excluirId} (la propia cita al reprogramar); usar {@code null} si no aplica.
     */
    List<Cita> solapadas(long recursoId, LocalDateTime inicio, LocalDateTime fin, Long excluirId);
}
