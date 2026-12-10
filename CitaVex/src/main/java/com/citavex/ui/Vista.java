package com.citavex.ui;

/** Contrato de las pestañas: reciben el contexto y cargan sus datos en segundo plano. */
public interface Vista {

    void inicializar(Contexto ctx);

    /** Acción principal de la vista (Ctrl+N): crear un elemento nuevo. Por defecto no hace nada. */
    default void accionPrincipal() {
    }

    /** Vuelve a leer los datos de la vista (p. ej. tras cambiar el catálogo o el horario). */
    default void refrescar() {
    }
}
