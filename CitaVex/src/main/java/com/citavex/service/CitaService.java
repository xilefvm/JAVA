package com.citavex.service;

import com.citavex.model.Cita;
import com.citavex.model.Cliente;
import com.citavex.model.EstadoCita;
import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import com.citavex.repository.CitaDetalle;
import com.citavex.repository.FiltroCitas;
import com.citavex.repository.Repositorios;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Reglas de negocio de la agenda.
 * <ul>
 *   <li>La hora de fin es inicio + duración del servicio.</li>
 *   <li>No se agenda en el pasado; los minutos se truncan a precisión de minuto.</li>
 *   <li>Un recurso no puede tener dos citas activas que se solapen (intervalos [inicio, fin)).</li>
 *   <li>Las transiciones de estado siguen {@link EstadoCita#puedeTransicionarA}.</li>
 * </ul>
 * Cada operación de escritura comprueba y escribe dentro de una misma transacción.
 * El trigger de SQLite queda como última barrera si dos hilos compiten por el mismo hueco.
 */
public final class CitaService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final Repositorios repos;
    private final Clock reloj;

    public CitaService(Repositorios repos, Clock reloj) {
        this.repos = Objects.requireNonNull(repos, "repos");
        this.reloj = Objects.requireNonNull(reloj, "reloj");
    }

    public Cita programar(NuevaCita datos) {
        Objects.requireNonNull(datos, "datos");
        return repos.transacciones().ejecutar(() -> {
            Cliente cliente = clienteExistente(datos.clienteId());
            Servicio servicio = servicioActivo(datos.servicioId());
            Recurso recurso = recursoActivo(datos.recursoId());
            LocalDateTime inicio = validarInicio(datos.inicio());
            LocalDateTime fin = inicio.plusMinutes(servicio.duracionMinutos());

            comprobarSinSolape(recurso.id(), inicio, fin, null);

            return repos.citas().insertar(new Cita(
                    null,
                    cliente.id(),
                    servicio.id(),
                    recurso.id(),
                    inicio,
                    fin,
                    EstadoCita.PROGRAMADA,
                    normalizar(datos.notas())));
        });
    }

    /** Mueve la cita a otra hora y/o recurso. Solo válido en estado PROGRAMADA o CONFIRMADA. */
    public Cita reprogramar(long citaId, LocalDateTime nuevoInicio, long nuevoRecursoId) {
        return repos.transacciones().ejecutar(() -> {
            Cita actual = citaExistente(citaId);
            if (actual.estado() != EstadoCita.PROGRAMADA && actual.estado() != EstadoCita.CONFIRMADA) {
                throw new ReglaNegocioException(
                        "Solo se pueden reprogramar citas programadas o confirmadas (estado actual: "
                                + actual.estado() + ")");
            }
            Servicio servicio = servicioExistente(actual.servicioId());
            Recurso recurso = recursoActivo(nuevoRecursoId);
            LocalDateTime inicio = validarInicio(nuevoInicio);
            LocalDateTime fin = inicio.plusMinutes(servicio.duracionMinutos());

            comprobarSinSolape(recurso.id(), inicio, fin, actual.id());

            Cita reprogramada = new Cita(
                    actual.id(),
                    actual.clienteId(),
                    actual.servicioId(),
                    recurso.id(),
                    inicio,
                    fin,
                    actual.estado(),
                    actual.notas());
            repos.citas().actualizar(reprogramada);
            return reprogramada;
        });
    }

    public Cita cambiarEstado(long citaId, EstadoCita destino) {
        return repos.transacciones().ejecutar(() -> {
            Cita actual = citaExistente(citaId);
            if (!actual.estado().puedeTransicionarA(destino)) {
                throw new ReglaNegocioException(
                        "No se puede pasar de " + actual.estado() + " a " + destino);
            }
            Cita actualizada = actual.conEstado(destino);
            repos.citas().actualizar(actualizada);
            return actualizada;
        });
    }

    public Cita cancelar(long citaId) {
        return cambiarEstado(citaId, EstadoCita.CANCELADA);
    }

    public List<CitaDetalle> buscar(FiltroCitas filtro) {
        return repos.citas().buscar(Objects.requireNonNull(filtro, "filtro"));
    }

    /**
     * Horas de inicio (cada 15 min) en las que cabe una cita de {@code duracionMin} para el recurso
     * dentro del horario del negocio. Ignora horas ya pasadas y la cita {@code excluirId} (al reprogramar).
     */
    public List<LocalTime> horasLibres(long recursoId, LocalDate dia, int duracionMin, Long excluirId) {
        Objects.requireNonNull(dia, "dia");
        if (duracionMin <= 0) {
            throw new IllegalArgumentException("La duración debe ser positiva");
        }
        Optional<HorarioNegocio.Franja> franja = HorarioNegocio.leer(repos.configuracion())
                .de(dia.getDayOfWeek());
        if (franja.isEmpty()) {
            return List.of(); // Día cerrado: no hay huecos que ofrecer.
        }
        LocalDateTime ahora = LocalDateTime.now(reloj);

        List<Cita> ocupadas = repos.citas().buscar(new FiltroCitas(dia, dia, null, recursoId, null)).stream()
                .map(CitaDetalle::cita)
                .filter(c -> c.estado().ocupaAgenda() && !Objects.equals(c.id(), excluirId))
                .toList();

        List<LocalTime> libres = new ArrayList<>();
        int desde = franja.get().apertura().toSecondOfDay() / 60;
        int hasta = franja.get().cierre().toSecondOfDay() / 60;
        for (int minuto = desde; minuto + duracionMin <= hasta; minuto += 15) {
            LocalDateTime inicio = dia.atTime(minuto / 60, minuto % 60);
            LocalDateTime fin = inicio.plusMinutes(duracionMin);
            if (inicio.isBefore(ahora)) {
                continue;
            }
            boolean ocupado = ocupadas.stream()
                    .anyMatch(c -> c.inicio().isBefore(fin) && c.fin().isAfter(inicio));
            if (!ocupado) {
                libres.add(inicio.toLocalTime());
            }
        }
        return libres;
    }

    // ---------------------------------------------------------------- reglas internas

    /** Trunca a minutos y rechaza horas nulas o pasadas respecto al reloj inyectado. */
    LocalDateTime validarInicio(LocalDateTime inicio) {
        if (inicio == null) {
            throw new ReglaNegocioException("Indica fecha y hora de la cita");
        }
        LocalDateTime truncado = inicio.truncatedTo(ChronoUnit.MINUTES);
        if (truncado.isBefore(LocalDateTime.now(reloj))) {
            throw new ReglaNegocioException("No se pueden agendar citas en el pasado");
        }
        return truncado;
    }

    private void comprobarSinSolape(long recursoId, LocalDateTime inicio, LocalDateTime fin, Long excluirId) {
        List<Cita> cruces = repos.citas().solapadas(recursoId, inicio, fin, excluirId);
        if (!cruces.isEmpty()) {
            Cita otra = cruces.getFirst();
            throw new SolapeCitaException("El recurso ya tiene una cita de "
                    + otra.inicio().format(HORA) + " a " + otra.fin().format(HORA)
                    + " que se solapa con este horario");
        }
    }

    private Cita citaExistente(long id) {
        return repos.citas().buscarPorId(id)
                .orElseThrow(() -> new ReglaNegocioException("La cita " + id + " no existe"));
    }

    private Cliente clienteExistente(long id) {
        return repos.clientes().buscarPorId(id)
                .orElseThrow(() -> new ReglaNegocioException("El cliente " + id + " no existe"));
    }

    private Servicio servicioExistente(long id) {
        return repos.servicios().buscarPorId(id)
                .orElseThrow(() -> new ReglaNegocioException("El servicio " + id + " no existe"));
    }

    private Servicio servicioActivo(long id) {
        Servicio servicio = servicioExistente(id);
        if (!servicio.activo()) {
            throw new ReglaNegocioException("El servicio «" + servicio.nombre() + "» está desactivado");
        }
        return servicio;
    }

    private Recurso recursoActivo(long id) {
        Recurso recurso = repos.recursos().buscarPorId(id)
                .orElseThrow(() -> new ReglaNegocioException("El recurso " + id + " no existe"));
        if (!recurso.activo()) {
            throw new ReglaNegocioException("El recurso «" + recurso.nombre() + "» está desactivado");
        }
        return recurso;
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
