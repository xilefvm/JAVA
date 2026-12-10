package com.citavex.bdd;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.citavex.bdd.Pantalla.boton;
import static com.citavex.bdd.Pantalla.visible;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hace capturas reales de cada pantalla y diálogo en una resolución de portátil (1366x768).
 * Sirve para revisar legibilidad y maquetación a ojo, con las imágenes en target/capturas.
 */
class CapturasVisualesTest {

    private static final Path SALIDA = Path.of("target", "capturas");

    @Test
    void capturaLasPantallasPrincipales() throws Exception {
        Files.createDirectories(SALIDA);
        Entorno.negocioConfigurado("PELUQUERIA", "Ana López");
        Entorno.citaManana("Ana López", "10:00");

        activar("Agenda", boton("Agenda"));
        activar("día siguiente", boton("›"));
        pausa(1500);
        capturar("01-agenda");

        activar("Nueva cita", visible(n -> n instanceof Button b
                && b.getStyleClass().contains("boton-grande")));
        Pantalla.esperar("título del diálogo Nueva cita", Pantalla.etiqueta("Nueva cita"));
        pausa(1500);
        capturar("02-dialogo-nueva-cita");
        activar("cancelar", boton("Cancelar"));

        activar("Clientes", boton("Clientes"));
        pausa(1000);
        capturar("03-clientes");

        activar("Catálogo", boton("Catálogo"));
        pausa(1000);
        capturar("04-catalogo");

        activar("Ajustes", boton("Ajustes"));
        pausa(1000);
        capturar("05-ajustes");

        Entorno.apagar();
        Entorno.negocioNuevo();
        pausa(2000);
        capturar("06-bienvenida");
    }

    @AfterAll
    static void apagar() throws Exception {
        Entorno.apagar();
    }

    // ------------------------------------------------------------ utilidades

    /** Captura las vistas sin depender de que el escritorio conceda el foco al ratón. */
    private static void activar(String descripcion, Predicate<Node> selector) throws Exception {
        ButtonBase control = (ButtonBase) Pantalla.esperar(descripcion, selector);
        Entorno.ejecutarEnFx(control::fire);
    }

    /** Guarda una imagen por cada ventana visible: la principal y los diálogos abiertos. */
    private static void capturar(String nombre) throws Exception {
        Window principal = Entorno.ventana();
        List<Window> ventanas = new ArrayList<>();
        Entorno.ejecutarEnFx(() -> Window.getWindows().stream()
                .filter(Window::isShowing).forEach(ventanas::add));
        assertTrue(!ventanas.isEmpty(), "No hay ventanas que capturar");

        // La principal siempre primero y con nombre propio; los diálogos numerados después.
        ventanas.remove(principal);
        ventanas.add(0, principal);
        int indice = 0;
        for (Window ventana : ventanas) {
            WritableImage[] imagen = new WritableImage[1];
            Entorno.ejecutarEnFx(() -> imagen[0] = ventana.getScene().snapshot(null));
            String sufijo = indice == 0 ? "" : "-dialogo" + indice;
            guardarPng(imagen[0], SALIDA.resolve(nombre + sufijo + ".png").toFile());
            indice++;
        }
    }

    private static void guardarPng(WritableImage imagen, File destino) throws Exception {
        int ancho = (int) imagen.getWidth();
        int alto = (int) imagen.getHeight();
        int[] pixeles = new int[ancho * alto];
        imagen.getPixelReader().getPixels(0, 0, ancho, alto,
                PixelFormat.getIntArgbInstance(), pixeles, 0, ancho);
        BufferedImage bi = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        bi.setRGB(0, 0, ancho, alto, pixeles, 0, ancho);
        ImageIO.write(bi, "png", destino);
    }

    private static void pausa(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
