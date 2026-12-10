package com.citavex.bdd;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.stage.Stage;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.GridPane;
import org.testfx.api.FxRobot;
import org.testfx.util.WaitForAsyncUtils;

import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Localiza y maneja controles como lo haría una persona. Solo considera nodos visibles,
 * porque todas las secciones de la app viven en la misma ventana y las ocultas también están en la escena.
 */
final class Pantalla {

    private static final FxRobot ROBOT = new FxRobot();
    /** Holgura generosa: con cobertura activa y en equipos lentos la interfaz tarda más en pintar. */
    private static final long TIEMPO_MAXIMO_MS = 15_000;

    private Pantalla() {
    }

    // ------------------------------------------------------------ acciones

    static void clic(String descripcion, Predicate<Node> como) {
        Node nodo = esperar(descripcion, como);
        apuntarA(nodo);
        ROBOT.clickOn(nodo);
        WaitForAsyncUtils.waitForFxEvents();
    }

    static void dobleClic(String descripcion, Predicate<Node> como) {
        Node nodo = esperar(descripcion, como);
        apuntarA(nodo);
        ROBOT.doubleClickOn(nodo);
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** Comprueba durante {@code milisegundos} que un elemento NO aparece. */
    static void comprobarQueNoAparece(String descripcion, Predicate<Node> como, long milisegundos) {
        long fin = System.currentTimeMillis() + milisegundos;
        while (System.currentTimeMillis() < fin) {
            WaitForAsyncUtils.waitForFxEvents();
            if (ROBOT.lookup(como).tryQuery().isPresent()) {
                throw new AssertionError("Apareció sin deberlo: " + descripcion);
            }
            dormir(200);
        }
    }

    /** Pulsa una tecla en la ventana que tiene el foco. */
    static void pulsar(javafx.scene.input.KeyCode tecla) {
        ROBOT.press(tecla).release(tecla);
        WaitForAsyncUtils.waitForFxEvents();
    }

    /** Los diálogos son ventanas aparte: TestFX debe calcular las coordenadas en la ventana del control. */
    private static void apuntarA(Node nodo) {
        ROBOT.targetWindow(nodo.getScene().getWindow());
    }

    static void escribir(Predicate<Node> campo, String descripcion, String texto) {
        Node nodo = esperar(descripcion, campo);
        WaitForAsyncUtils.asyncFx(() -> ((TextField) nodo).setText(texto));
        WaitForAsyncUtils.waitForFxEvents();
    }

    // -------------------------------------------------------------- esperas

    static Node esperar(String descripcion, Predicate<Node> como) {
        long limite = System.currentTimeMillis() + TIEMPO_MAXIMO_MS;
        while (true) {
            Optional<Node> encontrado = ROBOT.lookup(como).tryQuery();
            if (encontrado.isPresent()) {
                return encontrado.get();
            }
            if (System.currentTimeMillis() > limite) {
                throw new AssertionError("No apareció en pantalla: " + descripcion
                        + diagnostico());
            }
            WaitForAsyncUtils.waitForFxEvents();
            dormir(150);
        }
    }

    /** Qué botones de selección hay en pantalla y si se ven, para entender un fallo sin mirar la ventana. */
    private static String diagnostico() {
        StringBuilder texto = new StringBuilder("\nControl con el foco: ");
        Stage principal = Entorno.ventana();
        if (principal != null && principal.getScene() != null) {
            texto.append(principal.getScene().getFocusOwner());
        }
        texto.append("\nBotones de selección encontrados:");
        for (Node nodo : ROBOT.lookup((Node n) -> n instanceof ToggleButton).queryAll()) {
            ToggleButton boton = (ToggleButton) nodo;
            texto.append("\n  - «").append(boton.getText().replace('\n', ' '))
                    .append("» visible=").append(enPantalla(nodo))
                    .append(" tamaño=").append(boton.getBoundsInParent().getWidth())
                    .append("x").append(boton.getBoundsInParent().getHeight());
        }
        return texto.toString();
    }

    static void esperarHabilitado(String descripcion, Predicate<Node> como) {
        esperar(descripcion, visible(como).and(n -> !n.isDisabled()));
    }

    // ---------------------------------------------------------- localizadores

    /** Cualquier nodo visible: él mismo y todos sus ancestros. */
    static Predicate<Node> visible(Predicate<Node> condicion) {
        return nodo -> enPantalla(nodo) && condicion.test(nodo);
    }

    static Predicate<Node> boton(String... textos) {
        return visible(n -> n instanceof ButtonBase b && Arrays.asList(textos).contains(b.getText()));
    }

    static Predicate<Node> botonQueEmpieza(String inicio) {
        return visible(n -> n instanceof ButtonBase b && b.getText() != null && b.getText().startsWith(inicio));
    }

    static Predicate<Node> chipQueEmpieza(String inicio) {
        return visible(n -> n instanceof ToggleButton t && t.getText() != null && t.getText().startsWith(inicio));
    }

    static Predicate<Node> chipExacto(String texto) {
        return visible(n -> n instanceof ToggleButton t && texto.equals(t.getText()));
    }

    static Predicate<Node> etiqueta(String texto) {
        return visible(n -> n instanceof Labeled l && texto.equals(l.getText()));
    }

    static Predicate<Node> enLista(String texto) {
        return visible(n -> n instanceof Labeled l && texto.equals(l.getText()) && tieneAncestro(n, ListCell.class));
    }

    static Predicate<Node> bloqueDe(String clienta) {
        return visible(n -> n.getStyleClass().contains("bloque") && contieneTexto(n, clienta));
    }

    static Predicate<Node> aviso(String fragmento) {
        return visible(n -> n instanceof Labeled l && l.getStyleClass().contains("toast")
                && l.getText() != null && l.getText().contains(fragmento));
    }

    static Predicate<Node> mensajeDeAlerta(String fragmento) {
        return visible(n -> n instanceof Labeled l && l.getText() != null && l.getText().contains(fragmento)
                && tieneAncestro(n, DialogPane.class));
    }

    static Predicate<Node> botonDeAlerta(String... textos) {
        return visible(n -> n instanceof ButtonBase b && Arrays.asList(textos).contains(b.getText())
                && tieneAncestro(n, DialogPane.class));
    }

    static Predicate<Node> campoConPrompt(String prompt) {
        return visible(n -> n instanceof TextField t && prompt.equals(t.getPromptText()));
    }

    /** Campo de la columna de datos de un formulario en una fila concreta (columna 1). */
    static Predicate<Node> campoDeFormulario(int fila) {
        return visible(n -> {
            if (!(n instanceof TextField) || !tieneAncestro(n, GridPane.class)) {
                return false;
            }
            Integer f = GridPane.getRowIndex(n);
            Integer c = GridPane.getColumnIndex(n);
            return f != null && c != null && f == fila && c == 1;
        });
    }

    // ----------------------------------------------------------- utilidades

    /**
     * Visible de verdad: todos los ancestros visibles, la ventana mostrándose y el nodo ya con tamaño.
     * Así no se pulsa un botón de un diálogo que aún se está dibujando.
     */
    static boolean enPantalla(Node nodo) {
        for (Node actual = nodo; actual != null; actual = actual.getParent()) {
            if (!actual.isVisible()) {
                return false;
            }
        }
        if (nodo.getScene() == null || nodo.getScene().getWindow() == null
                || !nodo.getScene().getWindow().isShowing()) {
            return false;
        }
        return nodo.getBoundsInParent().getWidth() > 0 && nodo.getBoundsInParent().getHeight() > 0;
    }

    static boolean tieneAncestro(Node nodo, Class<?> tipo) {
        for (Node actual = nodo.getParent(); actual != null; actual = actual.getParent()) {
            if (tipo.isInstance(actual)) {
                return true;
            }
        }
        return false;
    }

    static boolean contieneTexto(Node nodo, String texto) {
        if (nodo instanceof Labeled l && l.getText() != null && l.getText().contains(texto)) {
            return true;
        }
        if (nodo instanceof Parent padre) {
            for (Node hijo : padre.getChildrenUnmodifiable()) {
                if (contieneTexto(hijo, texto)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void dormir(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
