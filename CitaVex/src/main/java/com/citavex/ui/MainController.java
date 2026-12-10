package com.citavex.ui;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.shape.SVGPath;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Ventana principal: barra lateral, secciones intercambiables, atajos de teclado y primer uso. */
public class MainController {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-ES"));

    @FXML
    private StackPane raiz;
    @FXML
    private StackPane contenido;
    @FXML
    private Button navAgenda;
    @FXML
    private Button navClientes;
    @FXML
    private Button navCatalogo;
    @FXML
    private Button navAjustes;
    @FXML
    private javafx.scene.control.Label fechaLabel;
    @FXML
    private VBox menu;
    @FXML
    private Label marcaTexto;
    @FXML
    private Label marcaSub;
    @FXML
    private Label atajosLabel;

    /** Por debajo de este ancho el menú lateral se compacta para dar sitio al contenido. */
    private static final double ANCHO_COMPACTO = 1180;
    private boolean compacto;

    private Contexto ctx;
    private final List<Vista> vistas = new ArrayList<>();
    private final List<Node> nodos = new ArrayList<>();
    private List<Button> botones;
    private int actual = -1;

    public void inicializar(Contexto ctx) {
        this.ctx = ctx;
        Avisos.registrar(raiz);
        fechaLabel.setText(capitalizar(FECHA.format(LocalDate.now())));

        anadir("/fxml/agenda.fxml");
        anadir("/fxml/clientes.fxml");
        anadir("/fxml/catalogo.fxml");
        anadir("/fxml/configuracion.fxml");
        botones = List.of(navAgenda, navClientes, navCatalogo, navAjustes);
        // Iconos vectoriales: nítidos a cualquier resolución y del color del tema.
        navAgenda.setGraphic(icono("M4 5h12v11H4z M4 9h12 M7 3v4 M13 3v4"));
        navClientes.setGraphic(icono("M10 4.5a2.8 2.8 0 1 0 0.01 0 M4.5 16a5.5 5.5 0 0 1 11 0"));
        navCatalogo.setGraphic(icono("M4 4h5v5H4z M11 4h5v5h-5z M4 11h5v5H4z M11 11h5v5h-5z"));
        navAjustes.setGraphic(icono("M4 6h12 M4 14h12 M7 4v4 M13 12v4"));

        raiz.sceneProperty().addListener((obs, antes, escena) -> {
            if (escena != null) {
                registrarAtajos(escena);
            }
        });
        raiz.widthProperty().addListener((obs, antes, ancho) -> compactar(ancho.doubleValue() < ANCHO_COMPACTO));
        compactar(raiz.getWidth() > 0 && raiz.getWidth() < ANCHO_COMPACTO);

        mostrar(0);

        // Primer uso: el asistente aparece cuando la ventana ya se ve, no antes.
        Tareas.ejecutar(() -> ctx.catalogo().bienvenidaCompletada(), completada -> {
            if (!completada) {
                Platform.runLater(() -> BienvenidaDialogo.mostrar(ctx, this::refrescarTodo));
            }
        });
    }

    @FXML
    private void irAAgenda() {
        mostrar(0);
    }

    @FXML
    private void irAClientes() {
        mostrar(1);
    }

    @FXML
    private void irACatalogo() {
        mostrar(2);
    }

    @FXML
    private void irAAjustes() {
        mostrar(3);
    }

    private void anadir(String recurso) {
        try {
            FXMLLoader cargador = new FXMLLoader(getClass().getResource(recurso));
            Node nodo = cargador.load();
            if (nodo instanceof javafx.scene.Parent padre) {
                Estilos.noRecortar(padre);
            }
            Vista vista = cargador.getController();
            vista.inicializar(ctx);
            nodo.setVisible(false);
            nodo.setManaged(false);
            contenido.getChildren().add(nodo);
            nodos.add(nodo);
            vistas.add(vista);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo cargar la vista " + recurso, e);
        }
    }

    private void mostrar(int indice) {
        for (int i = 0; i < nodos.size(); i++) {
            boolean visible = i == indice;
            nodos.get(i).setVisible(visible);
            nodos.get(i).setManaged(visible);
            if (botones != null) {
                Button boton = botones.get(i);
                if (visible) {
                    if (!boton.getStyleClass().contains("nav-activo")) {
                        boton.getStyleClass().add("nav-activo");
                    }
                } else {
                    boton.getStyleClass().remove("nav-activo");
                }
            }
        }
        if (indice != actual) {
            actual = indice;
            vistas.get(indice).refrescar();
        }
    }

    /**
     * Menú normal o compacto según el ancho. En compacto se mantienen las cuatro secciones
     * con nombres cortos y se ocultan la marca completa y los consejos del pie.
     */
    private void compactar(boolean estrecho) {
        if (estrecho == compacto) {
            return;
        }
        compacto = estrecho;
        double ancho = estrecho ? 128 : 200;
        menu.setPrefWidth(ancho);
        menu.setMinWidth(ancho);
        if (estrecho) {
            if (!menu.getStyleClass().contains("menu-compacto")) {
                menu.getStyleClass().add("menu-compacto");
            }
        } else {
            menu.getStyleClass().remove("menu-compacto");
        }
        marcaTexto.setText(estrecho ? "C" : "Citavex");
        marcaSub.setVisible(!estrecho);
        marcaSub.setManaged(!estrecho);
        atajosLabel.setVisible(!estrecho);
        atajosLabel.setManaged(!estrecho);
        navCatalogo.setText("Catálogo");
        // En compacto el icono va encima del texto; en normal, a la izquierda.
        for (Button boton : botones) {
            boton.setContentDisplay(estrecho ? ContentDisplay.TOP : ContentDisplay.LEFT);
        }
    }

    private void refrescarTodo() {
        vistas.forEach(Vista::refrescar);
    }

    private void registrarAtajos(Scene escena) {
        escena.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN),
                () -> vistas.get(actual).accionPrincipal());
        KeyCode[] numeros = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4};
        for (int i = 0; i < numeros.length; i++) {
            int indice = i;
            escena.getAccelerators().put(new KeyCodeCombination(numeros[i], KeyCombination.SHORTCUT_DOWN),
                    () -> mostrar(indice));
        }
    }

    private static Node icono(String trazo) {
        SVGPath forma = new SVGPath();
        forma.setContent(trazo);
        forma.getStyleClass().add("icono-menu");
        return forma;
    }

    private static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
