package com.citavex.service;

import com.citavex.config.DatabaseConfig;
import com.citavex.model.Cita;
import com.citavex.model.Cliente;
import com.citavex.model.EstadoCita;
import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import com.citavex.model.TipoRecurso;
import com.citavex.repository.FiltroCitas;
import com.citavex.repository.RepositorioException;
import com.citavex.repository.Repositorios;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reglas de agenda contra una base SQLite real en fichero temporal. */
class CitaServiceTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 9, 0);

    @TempDir
    Path carpeta;

    private HikariDataSource dataSource;
    private Repositorios repos;
    private CitaService citas;
    private long cliente;
    private long corte;
    private long color;
    private long inactivo;
    private long lucia;
    private long box;

    @BeforeEach
    void preparar() {
        dataSource = DatabaseConfig.crearDataSource(carpeta.resolve("test.db"));
        repos = Repositorios.crear(dataSource);
        Clock reloj = Clock.fixed(AHORA.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        citas = new CitaService(repos, reloj);

        cliente = repos.clientes().guardar(new Cliente(null, "Ana", null, null, null, null)).id();
        corte = repos.servicios().guardar(
                new Servicio(null, "Corte", 30, new BigDecimal("12.50"), "Pelo", true)).id();
        color = repos.servicios().guardar(
                new Servicio(null, "Color", 90, new BigDecimal("60.00"), "Pelo", true)).id();
        inactivo = repos.servicios().guardar(
                new Servicio(null, "Antiguo", 30, BigDecimal.TEN, "Pelo", false)).id();
        lucia = repos.recursos().guardar(new Recurso(null, "Lucía", TipoRecurso.PROFESIONAL, true)).id();
        box = repos.recursos().guardar(new Recurso(null, "Box 1", TipoRecurso.BOX, true)).id();
    }

    @AfterEach
    void cerrar() {
        dataSource.close();
    }

    @Test
    @DisplayName("La hora de fin es inicio más la duración del servicio")
    void calculaFinPorDuracion() {
        Cita cita = programar(lucia, "2026-12-14T10:00", corte);
        assertEquals(LocalDateTime.parse("2026-12-14T10:30"), cita.fin());
        assertEquals(EstadoCita.PROGRAMADA, cita.estado());

        Cita larga = programar(box, "2026-12-14T10:00", color);
        assertEquals(LocalDateTime.parse("2026-12-14T11:30"), larga.fin());
    }

    @Test
    @DisplayName("No se agenda en el pasado")
    void rechazaPasado() {
        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> programar(lucia, "2026-12-10T08:59", corte));
        assertTrue(ex.getMessage().contains("pasado"));
    }

    @Test
    @DisplayName("Una cita que empieza exactamente ahora sí es válida")
    void aceptaAhora() {
        assertEquals(LocalDateTime.parse("2026-12-10T09:30"),
                programar(lucia, "2026-12-10T09:00", corte).fin());
    }

    @Test
    @DisplayName("Solape parcial: empieza dentro de otra cita")
    void rechazaSolapeParcial() {
        programar(lucia, "2026-12-14T10:00", corte);
        assertThrows(SolapeCitaException.class, () -> programar(lucia, "2026-12-14T10:15", corte));
    }

    @Test
    @DisplayName("Solape envolvente: una cita nueva engloba a una existente")
    void rechazaCitaQueEnvuelve() {
        programar(lucia, "2026-12-14T10:00", corte);
        assertThrows(SolapeCitaException.class, () -> programar(lucia, "2026-12-14T09:50", color));
    }

    @Test
    @DisplayName("Citas contiguas no solapan: el intervalo es [inicio, fin)")
    void contiguasNoSolapan() {
        programar(lucia, "2026-12-14T10:00", corte);
        Cita contigua = programar(lucia, "2026-12-14T10:30", corte);
        assertEquals(LocalDateTime.parse("2026-12-14T11:00"), contigua.fin());
    }

    @Test
    @DisplayName("El mismo horario en otro recurso es válido")
    void mismoHorarioOtroRecurso() {
        programar(lucia, "2026-12-14T10:00", corte);
        assertEquals(box, programar(box, "2026-12-14T10:00", corte).recursoId());
    }

    @Test
    @DisplayName("Cancelar o marcar no asistió libera el hueco")
    void estadosLiberanHueco() {
        Cita cancelada = programar(lucia, "2026-12-14T10:00", corte);
        citas.cancelar(cancelada.id());
        programar(lucia, "2026-12-14T10:00", corte);

        Cita noAsistio = programar(lucia, "2026-12-14T11:00", corte);
        citas.cambiarEstado(noAsistio.id(), EstadoCita.NO_ASISTIO);
        programar(lucia, "2026-12-14T11:00", corte);
    }

    @Test
    @DisplayName("Reprogramar una cita no choca consigo misma")
    void reprogramarNoChocaConsigoMisma() {
        Cita cita = programar(lucia, "2026-12-14T10:00", corte);
        Cita movida = citas.reprogramar(cita.id(), LocalDateTime.parse("2026-12-14T10:15"), lucia);
        assertEquals(LocalDateTime.parse("2026-12-14T10:45"), movida.fin());
    }

    @Test
    @DisplayName("Reprogramar a un hueco ocupado lanza solape")
    void reprogramarAHuecoOcupado() {
        programar(lucia, "2026-12-14T10:00", corte);
        Cita otra = programar(lucia, "2026-12-14T11:00", corte);
        assertThrows(SolapeCitaException.class,
                () -> citas.reprogramar(otra.id(), LocalDateTime.parse("2026-12-14T10:15"), lucia));
    }

    @Test
    @DisplayName("Reprogramar puede cambiar de recurso")
    void reprogramarCambiaRecurso() {
        Cita cita = programar(lucia, "2026-12-14T10:00", corte);
        assertEquals(box, citas.reprogramar(cita.id(), LocalDateTime.parse("2026-12-14T10:00"), box).recursoId());
    }

    @Test
    @DisplayName("Transiciones de estado válidas e inválidas")
    void transicionesDeEstado() {
        Cita cita = programar(lucia, "2026-12-14T10:00", corte);
        assertEquals(EstadoCita.CONFIRMADA, citas.cambiarEstado(cita.id(), EstadoCita.CONFIRMADA).estado());
        assertEquals(EstadoCita.COMPLETADA, citas.cambiarEstado(cita.id(), EstadoCita.COMPLETADA).estado());

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> citas.cancelar(cita.id()));
        assertTrue(ex.getMessage().contains("COMPLETADA"));
    }

    @Test
    @DisplayName("Una cita completada no se puede reprogramar")
    void noReprogramaFinalizadas() {
        Cita cita = programar(lucia, "2026-12-14T10:00", corte);
        citas.cambiarEstado(cita.id(), EstadoCita.COMPLETADA);
        assertThrows(ReglaNegocioException.class,
                () -> citas.reprogramar(cita.id(), LocalDateTime.parse("2026-12-14T12:00"), lucia));
    }

    @Test
    @DisplayName("Un servicio desactivado no se puede agendar")
    void servicioDesactivado() {
        assertThrows(ReglaNegocioException.class, () -> programar(lucia, "2026-12-14T10:00", inactivo));
    }

    @Test
    @DisplayName("El trigger de SQLite rechaza un solape aunque se salte el servicio")
    void triggerComoRespaldo() {
        programar(lucia, "2026-12-14T10:00", corte);
        Cita directa = new Cita(null, cliente, corte, lucia,
                LocalDateTime.parse("2026-12-14T10:10"), LocalDateTime.parse("2026-12-14T10:40"),
                EstadoCita.PROGRAMADA, null);

        RepositorioException ex = assertThrows(RepositorioException.class,
                () -> repos.citas().insertar(directa));
        assertTrue(ex.getCause().getMessage().contains("Solape"));
    }

    @Test
    @DisplayName("La búsqueda por día devuelve nombres de cliente, servicio y recurso")
    void buscaPorDia() {
        programar(lucia, "2026-12-14T10:00", corte);
        programar(box, "2026-12-14T09:00", color);
        programar(box, "2026-12-15T09:00", corte);

        var detalle = citas.buscar(FiltroCitas.dia(LocalDate.of(2026, 12, 14)));

        assertEquals(2, detalle.size());
        assertEquals("09:00", detalle.get(0).cita().inicio().toLocalTime().toString());
        assertEquals("Ana", detalle.get(0).clienteNombre());
        assertEquals("Color", detalle.get(0).servicioNombre());
        assertEquals("Box 1", detalle.get(0).recursoNombre());
    }

    @Test
    @DisplayName("Las horas libres excluyen los huecos que chocan con una cita existente")
    void horasLibresRespetanOcupacion() {
        Cita ocupada = programar(box, "2026-12-14T10:00", corte);
        var libres = citas.horasLibres(box, LocalDate.of(2026, 12, 14), 30, null);

        assertTrue(libres.contains(LocalTime.of(9, 0)));
        assertTrue(libres.contains(LocalTime.of(10, 30)));
        assertFalse(libres.contains(LocalTime.of(9, 45)), "09:45-10:15 choca con 10:00-10:30");
        assertFalse(libres.contains(LocalTime.of(10, 0)));
        assertFalse(libres.contains(LocalTime.of(10, 15)));

        var sinExcluir = citas.horasLibres(box, LocalDate.of(2026, 12, 14), 30, ocupada.id());
        assertTrue(sinExcluir.contains(LocalTime.of(10, 0)), "al reprogramar, la propia cita no bloquea");
    }

    @Test
    @DisplayName("Las horas libres no pasan del cierre del negocio")
    void horasLibresRespetanCierre() {
        var libres = citas.horasLibres(lucia, LocalDate.of(2026, 12, 14), 60, null);
        assertTrue(libres.contains(LocalTime.of(19, 0)));
        assertFalse(libres.contains(LocalTime.of(19, 15)), "19:15 + 60 min superaría las 20:00");
    }

    @Test
    @DisplayName("Un día cerrado no ofrece horas libres")
    void diaCerradoSinHuecos() {
        // Solo abrimos los martes: el lunes 14 de diciembre queda cerrado.
        new HorarioNegocio(java.util.Map.of(java.time.DayOfWeek.TUESDAY, HorarioNegocio.POR_DEFECTO))
                .guardar(repos.configuracion());
        assertTrue(citas.horasLibres(lucia, LocalDate.of(2026, 12, 14), 30, null).isEmpty());
        assertFalse(citas.horasLibres(lucia, LocalDate.of(2026, 12, 15), 30, null).isEmpty());
    }

    private Cita programar(long recurso, String inicio, long servicio) {
        return citas.programar(new NuevaCita(cliente, servicio, recurso, LocalDateTime.parse(inicio), null));
    }
}
