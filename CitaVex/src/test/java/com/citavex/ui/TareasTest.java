package com.citavex.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TareasTest {

    @Test
    @DisplayName("Un solape de la base de datos se traduce a un mensaje humano")
    void solapeTraducido() {
        Exception causa = new Exception("Solape horario: el recurso ya tiene una cita en ese intervalo");
        RuntimeException error = new RuntimeException("No se pudo insertar la cita", causa);
        assertTrue(Tareas.mensajeAmigable(error).contains("ya está ocupado"));
    }

    @Test
    @DisplayName("Una restricción de clave foránea explica que el elemento está en uso")
    void claveForaneaTraducida() {
        RuntimeException error = new RuntimeException("FOREIGN KEY constraint failed");
        assertTrue(Tareas.mensajeAmigable(error).contains("en uso"));
    }

    @Test
    @DisplayName("Un fallo desconocido recibe un mensaje genérico sin detalles técnicos")
    void fallbackGenerico() {
        String mensaje = Tareas.mensajeAmigable(new RuntimeException("NullPointerException interno"));
        assertTrue(mensaje.contains("Revisa los datos"));
    }
}
