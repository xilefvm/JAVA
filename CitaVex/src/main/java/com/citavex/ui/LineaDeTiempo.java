package com.citavex.ui;

import com.citavex.model.Cita;
import com.citavex.model.EstadoCita;
import com.citavex.model.Recurso;
import com.citavex.repository.CitaDetalle;
import javafx.geometry.Insets;
import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Agenda del día en columnas (una por profesional, box o sillón) con franjas horarias.
 * Clic en una cita para seleccionarla; doble clic para reprogramarla; clic en un hueco para agendar ahí.
 */
public final class LineaDeTiempo extends ScrollPane {

    private static final double PX_POR_MINUTO = 1.6;
    private static final double ANCHO_HORAS = 58;
    private static final double ANCHO_COLUMNA_MIN = 170;
    private static final double ALTO_CABECERA = 56;
    private static final int PASO_HUECO_MIN = 15;

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Pane lienzo = new Pane();
    private final Map<Long, Region> bloques = new HashMap<>();
    /** Ancho de cada columna: se reparte el espacio disponible, sin bajar del mínimo legible. */
    private double anchoColumna = ANCHO_COLUMNA_MIN;
    private Datos ultimos;
    private Long seleccionId;
    private boolean repintarPendiente;

    private record Datos(LocalDate dia, LocalTime apertura, LocalTime cierre, List<Recurso> recursos,
                         List<CitaDetalle> citas, Long seleccionadaId) {
    }
    private LocalDate dia = LocalDate.now();
    private Consumer<CitaDetalle> alSeleccionar = c -> { };
    private Consumer<CitaDetalle> alDobleClic = c -> { };
    private BiConsumer<Recurso, LocalDateTime> alHueco = (r, t) -> { };

    public LineaDeTiempo() {
        setContent(lienzo);
        setFitToHeight(false);
        setFitToWidth(false);
        setPannable(false);
        getStyleClass().add("linea-tiempo");
        setHbarPolicy(ScrollBarPolicy.AS_NEEDED);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        // Al cambiar el tamaño de la ventana, se vuelve a repartir el ancho de las columnas.
        // El repintado se difiere: tocar los nodos dentro del cálculo de diseño de JavaFX provoca errores.
        widthProperty().addListener((obs, antes, ahora) -> {
            if (ultimos != null && !repintarPendiente) {
                repintarPendiente = true;
                Platform.runLater(() -> {
                    repintarPendiente = false;
                    repintar();
                });
            }
        });
        // Teclado: la agenda se puede recorrer sin ratón.
        setFocusTraversable(true);
        setOnKeyPressed(this::teclado);
    }

    /**
     * ←/↑ cita anterior · →/↓ cita siguiente · Inicio/Fin primera/última · Intro reprograma la seleccionada.
     * Las citas se recorren en orden de hora, de izquierda a derecha.
     */
    private void teclado(KeyEvent evento) {
        List<CitaDetalle> orden = citasNavegables();
        if (orden.isEmpty()) {
            return;
        }
        int actual = indiceDe(orden, seleccionId);
        int nuevo;
        switch (evento.getCode()) {
            case RIGHT, DOWN -> nuevo = actual < 0 ? 0 : Math.min(orden.size() - 1, actual + 1);
            case LEFT, UP -> nuevo = actual < 0 ? 0 : Math.max(0, actual - 1);
            case HOME -> nuevo = 0;
            case END -> nuevo = orden.size() - 1;
            case ENTER, SPACE -> {
                if (actual >= 0) {
                    alDobleClic.accept(orden.get(actual));
                }
                evento.consume();
                return;
            }
            default -> {
                return;
            }
        }
        evento.consume();
        seleccionar(orden.get(nuevo));
    }

    private void seleccionar(CitaDetalle detalle) {
        seleccionId = detalle.cita().id();
        marcarSeleccion(seleccionId);
        alSeleccionar.accept(detalle);
        desplazarA(detalle);
    }

    /** Lleva la vista a la cita seleccionada si queda fuera de pantalla. */
    private void desplazarA(CitaDetalle detalle) {
        if (ultimos == null) {
            return;
        }
        double y = ALTO_CABECERA + (minutos(detalle.cita().inicio().toLocalTime()) - minutos(ultimos.apertura()))
                * PX_POR_MINUTO;
        double altoContenido = lienzo.getHeight();
        double altoVisible = getHeight();
        if (altoContenido > altoVisible) {
            setVvalue(Math.max(0, Math.min(1, (y - altoVisible / 3) / (altoContenido - altoVisible))));
        }
    }

    private List<CitaDetalle> citasNavegables() {
        if (ultimos == null) {
            return List.of();
        }
        return ultimos.citas().stream()
                .filter(d -> indiceRecurso(ultimos.recursos(), d.cita().recursoId()) >= 0)
                .sorted(java.util.Comparator.comparing((CitaDetalle d) -> d.cita().inicio())
                        .thenComparingInt(d -> indiceRecurso(ultimos.recursos(), d.cita().recursoId())))
                .toList();
    }

    private static int indiceDe(List<CitaDetalle> orden, Long id) {
        for (int i = 0; i < orden.size(); i++) {
            if (orden.get(i).cita().id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** Repinta con los mismos datos, pero con la selección <em>actual</em> (no la de la última carga). */
    private void repintar() {
        Datos d = ultimos;
        mostrar(d.dia(), d.apertura(), d.cierre(), d.recursos(), d.citas(), seleccionId);
    }

    public void alSeleccionar(Consumer<CitaDetalle> accion) {
        this.alSeleccionar = accion;
    }

    public void alDobleClic(Consumer<CitaDetalle> accion) {
        this.alDobleClic = accion;
    }

    /** Resalta una cita sin repintar la agenda: así el doble clic no se pierde entre dos repintados. */
    public void marcarSeleccion(Long id) {
        seleccionId = id;
        bloques.forEach((citaId, bloque) -> {
            bloque.getStyleClass().remove("bloque-seleccionado");
            if (citaId.equals(id)) {
                bloque.getStyleClass().add("bloque-seleccionado");
            }
        });
    }

    public void alHueco(BiConsumer<Recurso, LocalDateTime> accion) {
        this.alHueco = accion;
    }

    /**
     * Repinta la agenda.
     *
     * @param seleccionadaId id de la cita a resaltar, o {@code null}
     */
    public void mostrar(LocalDate dia, LocalTime apertura, LocalTime cierre, List<Recurso> recursos,
                        List<CitaDetalle> citas, Long seleccionadaId) {
        lienzo.getChildren().clear();
        bloques.clear();
        this.dia = dia;
        this.ultimos = new Datos(dia, apertura, cierre, recursos, citas, seleccionadaId);
        this.seleccionId = seleccionadaId;
        int minutos = minutos(cierre) - minutos(apertura);
        double disponible = getWidth() - ANCHO_HORAS - 30;
        anchoColumna = Math.max(ANCHO_COLUMNA_MIN, disponible / Math.max(1, recursos.size()));
        double alto = ALTO_CABECERA + minutos * PX_POR_MINUTO + 24;
        double ancho = ANCHO_HORAS + recursos.size() * anchoColumna;
        lienzo.setPrefSize(ancho, alto);
        lienzo.setMinSize(ancho, alto);

        pintarRejilla(apertura, minutos, recursos.size());
        pintarCabeceras(recursos);
        pintarHuecos(apertura, minutos, recursos);
        pintarCitas(apertura, recursos, citas, seleccionadaId);
        pintarLineaActual(dia, apertura, cierre);
    }

    // ---------------------------------------------------------------- pintado

    private void pintarRejilla(LocalTime apertura, int minutos, int columnas) {
        int inicioMin = minutos(apertura);
        for (int m = 0; m <= minutos; m += 30) {
            double y = ALTO_CABECERA + m * PX_POR_MINUTO;
            Region linea = new Region();
            linea.getStyleClass().add(m % 60 == 0 ? "linea-hora" : "linea-media-hora");
            linea.relocate(ANCHO_HORAS, y);
            linea.resize(columnas * anchoColumna, 1);
            lienzo.getChildren().add(linea);

            if (m % 60 == 0) {
                Label hora = new Label(LocalTime.ofSecondOfDay((inicioMin + m) * 60L).format(HORA));
                hora.getStyleClass().add("hora");
                hora.relocate(6, y - 9);
                lienzo.getChildren().add(hora);
            }
        }
    }

    private void pintarCabeceras(List<Recurso> recursos) {
        for (int i = 0; i < recursos.size(); i++) {
            Recurso recurso = recursos.get(i);
            VBox cabecera = new VBox(2);
            cabecera.getStyleClass().add("cabecera-recurso");
            Label nombre = new Label(recurso.nombre());
            nombre.getStyleClass().add("cabecera-nombre");
            Label tipo = new Label(etiquetaTipo(recurso));
            tipo.getStyleClass().add("cabecera-tipo");
            cabecera.getChildren().addAll(nombre, tipo);
            cabecera.relocate(ANCHO_HORAS + i * anchoColumna, 0);
            cabecera.setPrefSize(anchoColumna, ALTO_CABECERA);
            cabecera.setPadding(new Insets(10, 12, 8, 12));
            lienzo.getChildren().add(cabecera);
        }
    }

    private void pintarHuecos(LocalTime apertura, int minutos, List<Recurso> recursos) {
        // Capa invisible que recoge los clics en zonas vacías. Las citas la tapan y consumen su propio clic.
        Region capa = new Region();
        capa.getStyleClass().add("capa-huecos");
        capa.relocate(ANCHO_HORAS, ALTO_CABECERA);
        capa.resize(recursos.size() * anchoColumna, minutos * PX_POR_MINUTO);
        capa.setOnMouseClicked(evento -> {
            int columna = (int) ((evento.getX()) / anchoColumna);
            if (columna < 0 || columna >= recursos.size()) {
                return;
            }
            double minutoBruto = evento.getY() / PX_POR_MINUTO;
            int minuto = (int) (minutoBruto / PASO_HUECO_MIN) * PASO_HUECO_MIN;
            LocalTime hora = apertura.plusMinutes(minuto);
            alHueco.accept(recursos.get(columna), LocalDateTime.of(dia, hora));
        });
        lienzo.getChildren().add(capa);
    }

    private void pintarCitas(LocalTime apertura, List<Recurso> recursos, List<CitaDetalle> citas, Long seleccionadaId) {
        int inicioMin = minutos(apertura);
        for (CitaDetalle detalle : citas) {
            Cita cita = detalle.cita();
            int columna = indiceRecurso(recursos, cita.recursoId());
            if (columna < 0) {
                continue;
            }
            int duracion = (int) cita.duracion().toMinutes();
            double y = ALTO_CABECERA + (minutos(cita.inicio().toLocalTime()) - inicioMin) * PX_POR_MINUTO;
            double alto = Math.max(26, duracion * PX_POR_MINUTO - 4);

            Region bloque = crearBloque(detalle, alto, duracion);
            if (seleccionadaId != null && seleccionadaId.equals(cita.id())) {
                bloque.getStyleClass().add("bloque-seleccionado");
            }
            bloque.relocate(ANCHO_HORAS + columna * anchoColumna + 6, y + 2);
            bloque.setPrefSize(anchoColumna - 12, alto);
            bloque.setOnMouseClicked(evento -> {
                evento.consume();
                requestFocus(); // para que las teclas (flechas, Intro) lleguen a la agenda
                if (evento.getClickCount() == 2) {
                    alDobleClic.accept(detalle);
                } else {
                    alSeleccionar.accept(detalle);
                }
            });
            bloques.put(cita.id(), bloque);
            lienzo.getChildren().add(bloque);
        }
    }

    private Region crearBloque(CitaDetalle detalle, double alto, int duracion) {
        Cita cita = detalle.cita();
        String rango = cita.inicio().format(HORA) + " – " + cita.fin().format(HORA);

        VBox contenido = new VBox(1);
        contenido.setPadding(new Insets(5, 8, 4, 10));
        Label titulo = new Label(detalle.clienteNombre());
        titulo.getStyleClass().add("bloque-titulo");
        Label detalleTexto = new Label(alto < 46
                ? rango + " · " + detalle.servicioNombre()
                : detalle.servicioNombre() + " · " + duracion + " min");
        detalleTexto.getStyleClass().add("bloque-detalle");
        contenido.getChildren().add(titulo);
        if (alto >= 46) {
            Label horas = new Label(rango);
            horas.getStyleClass().add("bloque-detalle");
            contenido.getChildren().addAll(detalleTexto, horas);
        } else {
            contenido.getChildren().add(detalleTexto);
        }

        VBox bloque = new VBox(contenido);
        bloque.getStyleClass().addAll("bloque", "bloque-" + nombreEstado(cita.estado()));
        bloque.setCursor(javafx.scene.Cursor.HAND);
        Tooltip.install(bloque, tooltip(detalle));
        return bloque;
    }

    private void pintarLineaActual(LocalDate dia, LocalTime apertura, LocalTime cierre) {
        LocalDateTime ahora = LocalDateTime.now();
        if (!dia.equals(ahora.toLocalDate())) {
            return;
        }
        LocalTime hora = ahora.toLocalTime();
        if (hora.isBefore(apertura) || hora.isAfter(cierre)) {
            return;
        }
        double y = ALTO_CABECERA + (minutos(hora) - minutos(apertura)) * PX_POR_MINUTO;
        Region linea = new Region();
        linea.getStyleClass().add("linea-ahora");
        linea.relocate(ANCHO_HORAS, y);
        linea.resize(lienzo.getPrefWidth() - ANCHO_HORAS, 2);
        linea.setMouseTransparent(true);
        lienzo.getChildren().add(linea);
    }

    // ----------------------------------------------------------------- utilidades

    private static Tooltip tooltip(CitaDetalle d) {
        Tooltip tip = new Tooltip(d.clienteNombre() + "\n" + d.servicioNombre() + " · "
                + d.cita().inicio().format(HORA) + "–" + d.cita().fin().format(HORA)
                + "\n" + etiquetaEstado(d.cita().estado()));
        tip.setShowDelay(Duration.millis(250));
        tip.getStyleClass().add("tooltip-cita");
        return tip;
    }

    private static int indiceRecurso(List<Recurso> recursos, long recursoId) {
        for (int i = 0; i < recursos.size(); i++) {
            if (recursos.get(i).id() == recursoId) {
                return i;
            }
        }
        return -1;
    }

    private static int minutos(LocalTime hora) {
        return hora.getHour() * 60 + hora.getMinute();
    }

    static String nombreEstado(EstadoCita estado) {
        return estado.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
    }

    static String etiquetaEstado(EstadoCita estado) {
        return switch (estado) {
            case PROGRAMADA -> "Programada";
            case CONFIRMADA -> "Confirmada";
            case COMPLETADA -> "Completada";
            case CANCELADA -> "Cancelada";
            case NO_ASISTIO -> "No asistió";
        };
    }

    private static String etiquetaTipo(Recurso recurso) {
        return switch (recurso.tipo()) {
            case PROFESIONAL -> "Profesional";
            case BOX -> "Box";
            case SILLON -> "Sillón";
        };
    }
}
