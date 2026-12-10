package com.citavex.ui;

import com.citavex.model.Cita;
import com.citavex.model.EstadoCita;
import com.citavex.model.Recurso;
import com.citavex.model.TipoRecurso;
import com.citavex.repository.CitaDetalle;
import javafx.application.Platform;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Lógica del teclado en la línea de tiempo, sin depender del foco de la ventana. */
class LineaDeTiempoTecladoTest {

    private static final LocalDate DIA = LocalDate.of(2026, 12, 14);

    @BeforeAll
    static void arrancarFx() {
        Platform.setImplicitExit(false);
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException yaArrancado) {
            // Otra prueba ya inició JavaFX.
        }
    }

    @Test
    @DisplayName("Intro sobre la cita seleccionada pide reprogramarla")
    void enterReprograma() throws Exception {
        Recurso lucia = new Recurso(1L, "Lucía", TipoRecurso.PROFESIONAL, true);
        CitaDetalle cita = detalle(10L, 1L, "10:00");
        AtomicReference<CitaDetalle> pedida = new AtomicReference<>();

        enFx(() -> {
            LineaDeTiempo linea = new LineaDeTiempo();
            linea.alDobleClic(pedida::set);
            linea.mostrar(DIA, LocalTime.of(9, 0), LocalTime.of(20, 0), List.of(lucia), List.of(cita), 10L);
            linea.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
        });

        assertNotNull(pedida.get(), "Intro debería reprogramar la cita seleccionada");
        assertEquals(10L, pedida.get().cita().id());
    }

    @Test
    @DisplayName("Las flechas recorren las citas en orden de hora")
    void flechasRecorren() throws Exception {
        Recurso lucia = new Recurso(1L, "Lucía", TipoRecurso.PROFESIONAL, true);
        CitaDetalle tarde = detalle(11L, 1L, "12:00");
        CitaDetalle manana = detalle(10L, 1L, "10:00");
        AtomicReference<CitaDetalle> seleccionada = new AtomicReference<>();

        enFx(() -> {
            LineaDeTiempo linea = new LineaDeTiempo();
            linea.alSeleccionar(seleccionada::set);
            linea.mostrar(DIA, LocalTime.of(9, 0), LocalTime.of(20, 0), List.of(lucia),
                    List.of(tarde, manana), null);
            linea.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.DOWN, false, false, false, false));
        });

        assertNotNull(seleccionada.get());
        assertEquals(10L, seleccionada.get().cita().id(), "la primera en el tiempo es la de las 10:00");
    }

    private static CitaDetalle detalle(long id, long recursoId, String hora) {
        LocalDateTime inicio = LocalDateTime.of(DIA, LocalTime.parse(hora));
        Cita cita = new Cita(id, 1L, 1L, recursoId, inicio, inicio.plusMinutes(30), EstadoCita.PROGRAMADA, null);
        return new CitaDetalle(cita, "Ana", "Corte", "Lucía");
    }

    private static void enFx(Runnable bloque) throws Exception {
        CompletableFuture<Void> hecho = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                bloque.run();
                hecho.complete(null);
            } catch (Throwable t) {
                hecho.completeExceptionally(t);
            }
        });
        hecho.get(15, TimeUnit.SECONDS);
    }
}
