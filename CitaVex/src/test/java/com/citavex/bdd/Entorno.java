package com.citavex.bdd;

import com.citavex.CitavexApp;
import com.citavex.config.DatabaseConfig;
import com.citavex.model.Cliente;
import com.citavex.repository.Repositorios;
import com.citavex.service.CatalogoService;
import com.citavex.service.CitaService;
import com.citavex.service.NuevaCita;
import com.zaxxer.hikari.HikariDataSource;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Prepara una base de datos temporal para cada escenario y arranca la aplicación real en su ventana.
 * Los datos de partida se escriben antes de arrancar; las citas adicionales se añaden con la
 * app en marcha (SQLite admite las dos conexiones) y aparecen al cambiar de sección.
 */
final class Entorno {

    private static CitavexApp aplicacion;
    private static Stage ventana;
    private static Path baseDeDatos;

    private Entorno() {
    }

    static void negocioConfigurado(String tipo, String clienta) throws Exception {
        crearBaseDeDatos();
        try (HikariDataSource ds = DatabaseConfig.crearDataSource(baseDeDatos)) {
            CatalogoService catalogo = new CatalogoService(Repositorios.crear(ds));
            catalogo.guardarConfiguracion(CatalogoService.CLAVE_TIPO_NEGOCIO, tipo);
            catalogo.sembrarEjemplos(tipo);
            catalogo.marcarBienvenidaCompletada();
            catalogo.guardarCliente(new Cliente(null, clienta, "600000001", null, null, null));
        }
        arrancar();
    }

    static void negocioNuevo() throws Exception {
        crearBaseDeDatos();
        arrancar();
    }

    /** Día de trabajo de los escenarios: mañana, o pasado mañana si mañana es domingo (cerrado). */
    static LocalDate diaDeTrabajo() {
        LocalDate dia = LocalDate.now().plusDays(1);
        return dia.getDayOfWeek() == java.time.DayOfWeek.SUNDAY ? dia.plusDays(1) : dia;
    }

    /** Añade una cita en el día de trabajo con la primera profesional y el servicio «Corte». */
    static void citaManana(String clienta, String hora) {
        try (HikariDataSource ds = DatabaseConfig.crearDataSource(baseDeDatos)) {
            Repositorios repos = Repositorios.crear(ds);
            CatalogoService catalogo = new CatalogoService(repos);
            Cliente cliente = catalogo.buscarClientes(clienta).stream()
                    .filter(c -> c.nombre().equals(clienta)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("No existe la clienta " + clienta));
            long servicio = catalogo.listarServicios().stream()
                    .filter(s -> s.nombre().equals("Corte")).findFirst().orElseThrow().id();
            long recurso = repos.recursos().listarActivos().get(0).id();

            CitaService citas = new CitaService(repos, Clock.systemDefaultZone());
            citas.programar(new NuevaCita(cliente.id(), servicio, recurso,
                    LocalDateTime.of(diaDeTrabajo(), LocalTime.parse(hora)), null));
        }
    }

    /** Cierra la aplicación y la vuelve a abrir sobre la misma base de datos, como un reinicio del PC. */
    static void reiniciar() throws Exception {
        apagar();
        arrancar();
    }

    static void apagar() throws Exception {
        if (aplicacion == null) {
            return;
        }
        ejecutarEnFx(() -> {
            // Cerramos también los diálogos que hayan quedado abiertos (bienvenida, avisos).
            // Copia previa: ocultar una ventana la quita de la lista que estamos recorriendo.
            for (javafx.stage.Window otra : new java.util.ArrayList<>(javafx.stage.Window.getWindows())) {
                if (otra != ventana && otra.isShowing()) {
                    otra.hide();
                }
            }
            ventana.close();
            aplicacion.stop();
        });
        aplicacion = null;
        ventana = null;
    }

    private static void arrancar() throws Exception {
        asegurarToolkit();
        ejecutarEnFx(() -> {
            try {
                aplicacion = new CitavexApp();
                ventana = new Stage();
                aplicacion.start(ventana);
            } catch (Exception e) {
                throw new IllegalStateException("No se pudo arrancar Citavex", e);
            }
        });
    }

    /** Inicializa el toolkit de JavaFX una sola vez; si ya estaba en marcha (otra prueba), no pasa nada. */
    private static void asegurarToolkit() {
        // Por defecto JavaFX termina el toolkit al cerrar la última ventana, y no puede reiniciarse
        // en la misma JVM. Como cada escenario abre y cierra su ventana, lo desactivamos.
        Platform.setImplicitExit(false);
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException yaIniciado) {
            // Ya estaba arrancado.
        }
    }

    static Stage ventana() {
        return ventana;
    }

    static void ejecutarEnFx(Runnable bloque) throws Exception {
        CompletableFuture<Void> resultado = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                bloque.run();
                resultado.complete(null);
            } catch (Throwable t) {
                resultado.completeExceptionally(t);
            }
        });
        resultado.get(20, TimeUnit.SECONDS);
    }

    private static void crearBaseDeDatos() throws IOException {
        baseDeDatos = Files.createTempFile("citavex-bdd-", ".db");
        System.setProperty("citavex.db", baseDeDatos.toString());
    }
}
