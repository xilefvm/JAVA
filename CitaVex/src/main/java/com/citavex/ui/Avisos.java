package com.citavex.ui;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Avisos flotantes discretos (toasts) sobre la ventana. Sustituyen a los mensajes fijos. */
public final class Avisos {

    private static StackPane raiz;
    private static Label actual;

    private Avisos() {
    }

    /** Se llama una vez desde la ventana principal, que debe ser un {@link StackPane}. */
    public static void registrar(StackPane ventana) {
        raiz = ventana;
    }

    public static void ok(String texto) {
        mostrar(texto, "toast-ok");
    }

    public static void info(String texto) {
        mostrar(texto, "toast-info");
    }

    private static void mostrar(String texto, String variante) {
        if (raiz == null) {
            return;
        }
        if (actual != null) {
            raiz.getChildren().remove(actual);
        }
        Label aviso = new Label(texto);
        aviso.getStyleClass().addAll("toast", variante);
        aviso.setMouseTransparent(true);
        StackPane.setAlignment(aviso, Pos.BOTTOM_CENTER);
        StackPane.setMargin(aviso, new Insets(0, 0, 28, 0));
        raiz.getChildren().add(aviso);
        actual = aviso;

        FadeTransition desvanecer = new FadeTransition(Duration.millis(400), aviso);
        desvanecer.setFromValue(1);
        desvanecer.setToValue(0);
        SequentialTransition secuencia = new SequentialTransition(
                new PauseTransition(Duration.seconds(2.4)), desvanecer);
        secuencia.setOnFinished(evento -> {
            raiz.getChildren().remove(aviso);
            if (actual == aviso) {
                actual = null;
            }
        });
        secuencia.play();
    }
}
