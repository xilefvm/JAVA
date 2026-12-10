package com.citavex.service;

import com.citavex.config.DatabaseConfig;
import com.citavex.repository.Repositorios;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogoServiceTest {

    @TempDir
    Path carpeta;

    private HikariDataSource dataSource;
    private Repositorios repos;
    private CatalogoService catalogo;

    @BeforeEach
    void preparar() {
        dataSource = DatabaseConfig.crearDataSource(carpeta.resolve("catalogo.db"));
        repos = Repositorios.crear(dataSource);
        catalogo = new CatalogoService(repos);
    }

    @AfterEach
    void cerrar() {
        dataSource.close();
    }

    @Test
    @DisplayName("Los ejemplos de peluquería cargan servicios y recursos")
    void sembrarPeluqueria() {
        assertTrue(catalogo.sembrarEjemplos("PELUQUERIA"));
        assertEquals(4, catalogo.listarServicios().size());
        assertEquals(3, catalogo.listarRecursos().size());
    }

    @Test
    @DisplayName("Los ejemplos no se duplican ni pisan un catálogo existente")
    void sembrarNoDuplica() {
        assertTrue(catalogo.sembrarEjemplos("CLINICA"));
        assertFalse(catalogo.sembrarEjemplos("TALLER"));
        assertEquals(3, catalogo.listarServicios().size());
    }

    @Test
    @DisplayName("El horario se guarda y se lee; sin configurar usa 09:00-20:00")
    void horarioIdaYVuelta() {
        // Por defecto: lunes a sábado 09:00-20:00, domingo cerrado
        assertTrue(catalogo.leerHorario().de(java.time.DayOfWeek.MONDAY).isPresent());
        assertTrue(catalogo.leerHorario().de(java.time.DayOfWeek.SUNDAY).isEmpty());

        catalogo.guardarHorario(HorarioNegocio.uniforme(LocalTime.of(8, 30), LocalTime.of(14, 0),
                java.util.Set.of(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.FRIDAY)));
        HorarioNegocio leido = catalogo.leerHorario();
        assertEquals(LocalTime.of(8, 30), leido.de(java.time.DayOfWeek.FRIDAY).orElseThrow().apertura());
        assertTrue(leido.de(java.time.DayOfWeek.TUESDAY).isEmpty(), "los días no marcados quedan cerrados");
    }

    @Test
    @DisplayName("Un tramo con cierre anterior a la apertura se rechaza")
    void horarioInvalido() {
        assertThrows(IllegalArgumentException.class,
                () -> new HorarioNegocio.Franja(LocalTime.of(20, 0), LocalTime.of(9, 0)));
    }

    @Test
    @DisplayName("Completar el asistente guarda la elección y sobrevive a un reinicio")
    void asistenteNoVuelveASalir() throws Exception {
        assertFalse(catalogo.bienvenidaCompletada());
        catalogo.completarBienvenida("CLINICA",
                HorarioNegocio.uniforme(LocalTime.of(9, 0), LocalTime.of(14, 0),
                        java.util.Set.of(java.time.DayOfWeek.MONDAY)), true);

        // «Reinicio»: otra conexión al mismo fichero, como al volver a abrir la aplicación.
        try (com.zaxxer.hikari.HikariDataSource reinicio =
                     DatabaseConfig.crearDataSource(carpeta.resolve("catalogo.db"))) {
            CatalogoService tras = new CatalogoService(Repositorios.crear(reinicio));
            assertTrue(tras.bienvenidaCompletada(), "el asistente no debe volver a salir");
            assertEquals("CLINICA", tras.leerConfiguracion(CatalogoService.CLAVE_TIPO_NEGOCIO, "?"));
            assertTrue(tras.leerHorario().de(java.time.DayOfWeek.MONDAY).isPresent());
            assertFalse(tras.listarServicios().isEmpty(), "los ejemplos se cargaron");
        }
    }

    @Test
    @DisplayName("La bienvenida se marca como completada una sola vez")
    void bienvenida() {
        assertFalse(catalogo.bienvenidaCompletada());
        catalogo.marcarBienvenidaCompletada();
        assertTrue(catalogo.bienvenidaCompletada());
    }
}
