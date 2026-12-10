package com.citavex;

/**
 * Punto de entrada real de la aplicación.
 * <p>
 * No extiende {@code Application}: con JavaFX en el classpath, lanzar directamente
 * una subclase de {@code Application} provoca el error "JavaFX runtime components are missing".
 * Este indirecto lo evita y es el que usa {@code mvn javafx:run}.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        CitavexApp.main(args);
    }
}
