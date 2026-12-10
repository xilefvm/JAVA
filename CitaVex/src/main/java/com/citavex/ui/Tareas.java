package com.citavex.ui;

import com.citavex.service.ReglaNegocioException;
import javafx.concurrent.Task;
import javafx.scene.control.Alert;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ejecuta trabajo de base de datos en un hilo de fondo. El callback de éxito y el de error
 * se invocan en el hilo de JavaFX, así que pueden tocar controles directamente.
 */
public final class Tareas {

    /**
     * Una sola cola de trabajo en un hilo: las tareas se ejecutan en el orden en que se piden.
     * Así una respuesta antigua nunca llega después de una más reciente y no pisa la vista.
     * SQLite escribe de todas formas en serie, así que no se pierde paralelismo útil.
     */
    private static final Logger LOG = Logger.getLogger(Tareas.class.getName());

    private static final ExecutorService COLA = Executors.newSingleThreadExecutor(r -> {
        Thread hilo = new Thread(r, "citavex-bd");
        hilo.setDaemon(true);
        return hilo;
    });

    /** Falso mientras la aplicación está cerrada: así no llegan errores tardíos de una base ya cerrada. */
    private static volatile boolean activa = true;

    private Tareas() {
    }

    /** Se llama al arrancar la aplicación. */
    public static void activar() {
        activa = true;
    }

    /** Se llama al cerrar la aplicación: las tareas pendientes se descartan en silencio. */
    public static void desactivar() {
        activa = false;
    }

    public static <T> void ejecutar(Callable<T> trabajo, Consumer<T> alCompletar) {
        ejecutar(trabajo, alCompletar, () -> {});
    }

    public static <T> void ejecutar(Callable<T> trabajo, Consumer<T> alCompletar, Runnable alTerminar) {
        if (!activa) {
            return;
        }
        Task<T> tarea = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.call();
            }
        };
        tarea.setOnSucceeded(evento -> {
            alTerminar.run();
            alCompletar.accept(tarea.getValue());
        });
        tarea.setOnFailed(evento -> {
            alTerminar.run();
            mostrarError(tarea.getException());
        });
        COLA.execute(tarea);
    }

    /**
     * Muestra el error. Las reglas de negocio se muestran tal cual; los fallos de base de datos
     * se traducen a un mensaje comprensible y el detalle técnico queda en el registro.
     */
    public static void mostrarError(Throwable error) {
        if (error != null) {
            LOG.log(Level.SEVERE, "Error en la operación", error);
        }
        if (!activa) {
            return; // La aplicación ya se cerró: nada que mostrar.
        }
        boolean deNegocio = error instanceof ReglaNegocioException;
        Alert alerta = new Alert(deNegocio ? Alert.AlertType.WARNING : Alert.AlertType.ERROR);
        alerta.setTitle("Citavex");
        alerta.setHeaderText(deNegocio ? "No se puede completar la operación" : "No se pudo completar la operación");
        alerta.setContentText(deNegocio ? error.getMessage() : mensajeAmigable(error));
        Estilos.aplicar(alerta);
        alerta.showAndWait();
    }

    static String mensajeAmigable(Throwable error) {
        String detalle = error == null ? "" : String.valueOf(error.getMessage());
        Throwable causa = error == null ? null : error.getCause();
        String texto = detalle + " " + (causa == null ? "" : String.valueOf(causa.getMessage()));
        if (texto.contains("Solape horario")) {
            return "Ese horario ya está ocupado por otra cita. Elige otra hora.";
        }
        if (texto.contains("FOREIGN KEY")) {
            return "Este elemento está en uso en otras citas y no se puede eliminar.";
        }
        return "Revisa los datos e inténtalo de nuevo. Si el problema continúa, consulta el registro de la aplicación.";
    }
}
