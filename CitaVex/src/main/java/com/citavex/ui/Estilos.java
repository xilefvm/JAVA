package com.citavex.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;

import java.util.Objects;

/**
 * Los diálogos y alertas son ventanas aparte: no heredan la hoja de estilos de la ventana principal.
 * Este helper la aplica a cada uno para que todo el sistema visual sea coherente.
 */
final class Estilos {

    private static final String HOJA = Objects.requireNonNull(
            Estilos.class.getResource("/css/citavex.css"), "Falta citavex.css").toExternalForm();

    private Estilos() {
    }

    static void aplicar(Dialog<?> dialogo) {
        aplicar(dialogo.getDialogPane());
    }

    static void aplicar(Alert alerta) {
        aplicar(alerta.getDialogPane());
    }

    /**
     * Textos y botones con su tamaño natural: JavaFX los encogería hasta mostrar «…» en cuanto falte espacio.
     * Se aplica al árbol completo al cargar una vista o montar un diálogo.
     */
    static void noRecortar(javafx.scene.Parent raiz) {
        for (javafx.scene.Node nodo : raiz.getChildrenUnmodifiable()) {
            if (nodo instanceof javafx.scene.control.Labeled etiqueta) {
                etiqueta.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            }
            if (nodo instanceof javafx.scene.Parent padre) {
                noRecortar(padre);
            }
        }
    }

    private static void aplicar(DialogPane panel) {
        // Los botones estándar de JavaFX usan el idioma del sistema.
        if (panel.lookupButton(ButtonType.CANCEL) instanceof Button cancelar) {
            cancelar.setText("Cancelar");
        }
        if (panel.lookupButton(ButtonType.OK) instanceof Button aceptar) {
            aceptar.setText("Aceptar");
        }
        if (!panel.getStylesheets().contains(HOJA)) {
            panel.getStylesheets().add(HOJA);
        }
        if (!panel.getStyleClass().contains("dialogo-cita")) {
            panel.getStyleClass().add("dialogo-cita");
        }
    }
}
