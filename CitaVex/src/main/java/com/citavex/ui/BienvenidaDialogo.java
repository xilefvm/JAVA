package com.citavex.ui;

import com.citavex.service.CatalogoService;
import com.citavex.service.HorarioNegocio;
import com.citavex.service.ReglaNegocioException;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Asistente del primer arranque: tipo de negocio, días y horario, y datos de ejemplo.
 * Solo se muestra una vez; lo elegido se guarda aunque el usuario cierre la ventana.
 */
final class BienvenidaDialogo {

    private static final Map<String, String> DESCRIPCION = Map.of(
            "PELUQUERIA", "Cortes, color y tratamientos",
            "CLINICA", "Consultas, revisiones y terapias",
            "TALLER", "Revisiones, reparaciones y diagnósticos",
            "GENERAL", "Cualquier otro tipo de cita");
    private static final List<String> TIPOS = List.of("PELUQUERIA", "CLINICA", "TALLER", "GENERAL");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private BienvenidaDialogo() {
    }

    static void mostrar(Contexto ctx, Runnable alTerminar) {
        ToggleGroup grupo = new ToggleGroup();
        GridPane tipos = new GridPane();
        tipos.setHgap(12);
        tipos.setVgap(12);
        for (int i = 0; i < TIPOS.size(); i++) {
            String tipo = TIPOS.get(i);
            ToggleButton tarjeta = new ToggleButton(CatalogoService.NOMBRE_TIPO.get(tipo)
                    + "\n" + DESCRIPCION.get(tipo));
            tarjeta.setUserData(tipo);
            tarjeta.setToggleGroup(grupo);
            tarjeta.getStyleClass().add("tarjeta-tipo");
            tarjeta.setMaxWidth(Double.MAX_VALUE);
            tarjeta.setPrefWidth(345);
            tarjeta.setWrapText(true);
            tipos.add(tarjeta, i % 2, i / 2);
        }
        grupo.selectToggle(grupo.getToggles().get(0));

        // Días de apertura: lunes a sábado por defecto.
        Map<DayOfWeek, CheckBox> dias = new EnumMap<>(DayOfWeek.class);
        HBox fila = new HBox(14);
        for (DayOfWeek dia : DayOfWeek.values()) {
            CheckBox casilla = new CheckBox(dia.getDisplayName(java.time.format.TextStyle.SHORT,
                    java.util.Locale.forLanguageTag("es-ES")));
            casilla.setSelected(dia != DayOfWeek.SUNDAY);
            dias.put(dia, casilla);
            fila.getChildren().add(casilla);
        }

        TextField apertura = new TextField("09:00");
        TextField cierre = new TextField("20:00");
        apertura.setPrefWidth(90);
        cierre.setPrefWidth(90);
        CheckBox ejemplos = new CheckBox("Cargar servicios y profesionales de ejemplo (los editarás o borrarás después)");
        ejemplos.setSelected(true);

        Label titulo = new Label("Bienvenido a Citavex");
        titulo.getStyleClass().add("titulo-bienvenida");
        Label subtitulo = new Label("Cuéntanos a qué te dedicas y lo dejamos listo en un momento.");
        subtitulo.getStyleClass().add("ayuda");

        VBox contenido = new VBox(16,
                titulo, subtitulo,
                etiqueta("¿A qué se dedica tu negocio?"), tipos,
                etiqueta("¿Qué días abres?"), fila,
                etiqueta("Horario de atención"),
                new HBox(10, new Label("Abrimos a las"), apertura, new Label("y cerramos a las"), cierre),
                ejemplos);
        contenido.setPadding(new Insets(6));

        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Citavex");
        dialogo.setHeaderText(null);
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        Estilos.aplicar(dialogo);
        Button empezar = (Button) dialogo.getDialogPane().lookupButton(ButtonType.OK);
        empezar.setText("Empezar");
        empezar.getStyleClass().add("boton-primario");

        // Si el horario o los días no son válidos, no cerramos el diálogo y explicamos qué corregir.
        empezar.addEventFilter(ActionEvent.ACTION, evento -> {
            try {
                horarioDesde(dias, apertura.getText(), cierre.getText());
            } catch (ReglaNegocioException e) {
                Tareas.mostrarError(e);
                evento.consume();
            }
        });

        Optional<ButtonType> respuesta = dialogo.showAndWait();
        boolean empezado = respuesta.orElse(ButtonType.CANCEL) == ButtonType.OK;
        String tipo = grupo.getSelectedToggle() == null
                ? "GENERAL" : (String) grupo.getSelectedToggle().getUserData();

        // Lo elegido se guarda siempre, también si se cierra la ventana. Si el horario no es válido, el de por defecto.
        HorarioNegocio horario;
        try {
            horario = horarioDesde(dias, apertura.getText(), cierre.getText());
        } catch (ReglaNegocioException e) {
            horario = HorarioNegocio.porDefecto();
        }
        HorarioNegocio elegido = horario;
        boolean cargarEjemplos = empezado && ejemplos.isSelected();

        // Todo en una transacción: o se guarda la elección completa y la marca, o nada.
        Tareas.ejecutar(() -> {
            ctx.catalogo().completarBienvenida(tipo, elegido, cargarEjemplos);
            return null;
        }, ignorado -> {
            if (empezado) {
                Avisos.ok("¡Listo! Ya puedes agendar tu primera cita");
            }
            alTerminar.run();
        });
    }

    /** Franja común para los días marcados. Lanza {@link ReglaNegocioException} si algo no cuadra. */
    private static HorarioNegocio horarioDesde(Map<DayOfWeek, CheckBox> dias, String apertura, String cierre) {
        Set<DayOfWeek> marcados = new java.util.HashSet<>();
        dias.forEach((dia, casilla) -> {
            if (casilla.isSelected()) {
                marcados.add(dia);
            }
        });
        if (marcados.isEmpty()) {
            throw new ReglaNegocioException("Marca al menos un día de apertura");
        }
        try {
            return HorarioNegocio.uniforme(LocalTime.parse(apertura.strip(), HORA),
                    LocalTime.parse(cierre.strip(), HORA), marcados);
        } catch (RuntimeException e) {
            throw new ReglaNegocioException(
                    "Revisa el horario: usa formato HH:mm y un cierre posterior a la apertura");
        }
    }

    private static Label etiqueta(String texto) {
        Label etiqueta = new Label(texto);
        etiqueta.getStyleClass().add("paso");
        return etiqueta;
    }
}
