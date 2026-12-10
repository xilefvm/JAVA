package com.citavex.ui;

import com.citavex.config.DatabaseConfig;
import com.citavex.model.Cliente;
import com.citavex.model.Recurso;
import com.citavex.repository.CitaDetalle;
import com.citavex.repository.FiltroCitas;
import com.citavex.repository.Repositorios;
import com.citavex.service.CatalogoService;
import com.citavex.service.CitaService;
import com.citavex.service.NuevaCita;
import com.zaxxer.hikari.HikariDataSource;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test de humo de la interfaz: construye la ventana principal, la línea de tiempo y el diálogo
 * de nueva cita sobre una base real. No muestra ventanas ni espera clics; detecta excepciones de
 * construcción y de pintado. Si el entorno no tiene pantalla, el test se omite.
 */
class InterfazSmokeTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 14);

    @TempDir
    static Path carpeta;

    private static HikariDataSource dataSource;
    private static Repositorios repos;
    private static CatalogoService catalogo;
    private static CitaService citas;
    private static boolean fxDisponible;

    @BeforeAll
    static void arrancar() {
        Platform.setImplicitExit(false);
        try {
            Platform.startup(() -> { });
            fxDisponible = true;
        } catch (IllegalStateException yaArrancado) {
            // Otra prueba de la misma JVM ya inició JavaFX: lo reutilizamos.
            fxDisponible = true;
        } catch (RuntimeException e) {
            fxDisponible = false;
        }
        dataSource = DatabaseConfig.crearDataSource(carpeta.resolve("humo.db"));
        repos = Repositorios.crear(dataSource);
        catalogo = new CatalogoService(repos);
        Clock reloj = Clock.fixed(LocalDateTime.of(2026, 12, 10, 9, 0)
                .atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        citas = new CitaService(repos, reloj);
    }

    @AfterAll
    static void cerrar() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @Test
    @DisplayName("La ventana principal y todas sus vistas se construyen con datos reales")
    void ventanaPrincipalConstruye() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(fxDisponible, "Sin toolkit gráfico en este entorno");
        prepararDatos();

        enFx(() -> {
            FXMLLoader cargador = new FXMLLoader(getClass().getResource("/fxml/main.fxml"));
            try {
                StackPane raiz = cargador.load();
                ((MainController) cargador.getController()).inicializar(contexto());
                assertNotNull(raiz);
                // Comprobación de estilos: cada clase del FXML debe llegar como clase CSS separada.
                assertFalse(raiz.lookupAll(".boton-grande").isEmpty(),
                        "El FXML debe aplicar «boton-primario boton-grande» como dos clases CSS");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    @Test
    @DisplayName("La línea de tiempo pinta citas, columnas y huecos sin errores")
    void lineaDeTiempoPinta() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(fxDisponible, "Sin toolkit gráfico en este entorno");
        prepararDatos();
        List<Recurso> recursos = repos.recursos().listarActivos();
        List<CitaDetalle> detalle = citas.buscar(FiltroCitas.dia(DIA));

        enFx(() -> {
            LineaDeTiempo linea = new LineaDeTiempo();
            linea.mostrar(DIA, LocalTime.of(9, 0), LocalTime.of(20, 0), recursos, detalle, null);
            linea.mostrar(DIA, LocalTime.of(9, 0), LocalTime.of(20, 0), List.of(), List.of(), null);
            assertTrue(linea.getContent() != null);
        });
    }

    @Test
    @DisplayName("El diálogo de nueva cita se construye con catálogos y horas libres")
    void dialogoNuevaCitaConstruye() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(fxDisponible, "Sin toolkit gráfico en este entorno");
        prepararDatos();
        NuevaCitaDialogo.Catalogos cat = new NuevaCitaDialogo.Catalogos(
                catalogo.buscarClientes(""),
                catalogo.listarServicios(),
                repos.recursos().listarActivos());

        enFx(() -> {
            NuevaCitaDialogo dialogo = new NuevaCitaDialogo(contexto(), cat, null,
                    LocalDateTime.of(DIA, LocalTime.of(10, 0)), null);
            assertNotNull(dialogo);
        });
    }

    @Test
    @DisplayName("El primer agendamiento de la demo funciona de extremo a extremo")
    void agendarDemo() {
        prepararDatos();
        Cliente cliente = catalogo.buscarClientes("").get(0);
        var servicio = catalogo.listarServicios().get(0);
        var recurso = repos.recursos().listarActivos().get(0);
        var cita = citas.programar(new NuevaCita(cliente.id(), servicio.id(), recurso.id(),
                LocalDateTime.of(DIA, LocalTime.of(11, 0)), null));
        assertEquals(LocalTime.of(11, 0), cita.inicio().toLocalTime());
    }

    // ----------------------------------------------------------- utilidades

    private static Contexto contexto() {
        return new Contexto(citas, catalogo,
                new com.citavex.service.CopiasSeguridad(dataSource, carpeta.resolve("humo.db")));
    }

    private static synchronized void prepararDatos() {
        if (catalogo.buscarClientes("").isEmpty()) {
            catalogo.marcarBienvenidaCompletada();
            catalogo.sembrarEjemplos("PELUQUERIA");
            Cliente ana = catalogo.guardarCliente(new Cliente(null, "Ana López", "600111222", null, null, null));
            var corte = catalogo.listarServicios().get(0);
            var recurso = repos.recursos().listarActivos().get(0);
            citas.programar(new NuevaCita(ana.id(), corte.id(), recurso.id(),
                    LocalDateTime.of(DIA, LocalTime.of(10, 0)), "Primera visita"));
        }
    }

    /** Ejecuta el bloque en el hilo de JavaFX y propaga cualquier excepción al test. */
    private static void enFx(Runnable bloque) throws Exception {
        CompletableFuture<Void> resultado = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                bloque.run();
                resultado.complete(null);
            } catch (Throwable t) {
                resultado.completeExceptionally(t);
            }
        });
        resultado.get(30, TimeUnit.SECONDS);
    }
}
