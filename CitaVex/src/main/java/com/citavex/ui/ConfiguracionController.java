package com.citavex.ui;

import com.citavex.service.CatalogoService;
import com.citavex.service.HorarioNegocio;
import com.citavex.service.ReglaNegocioException;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Ajustes del negocio: tipo, horario de cada día de la semana y etiqueta del dato extra. */
public class ConfiguracionController implements Vista {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final Map<DayOfWeek, String> NOMBRE_DIA = Map.of(
            DayOfWeek.MONDAY, "Lunes", DayOfWeek.TUESDAY, "Martes", DayOfWeek.WEDNESDAY, "Miércoles",
            DayOfWeek.THURSDAY, "Jueves", DayOfWeek.FRIDAY, "Viernes", DayOfWeek.SATURDAY, "Sábado",
            DayOfWeek.SUNDAY, "Domingo");

    @FXML
    private ComboBox<String> tipoNegocio;
    @FXML
    private TextField etiquetaField;
    @FXML
    private VBox horarioBox;
    @FXML
    private Label resumenLabel;

    private final Map<DayOfWeek, CheckBox> abiertos = new EnumMap<>(DayOfWeek.class);
    private final Map<DayOfWeek, TextField> aperturas = new EnumMap<>(DayOfWeek.class);
    private final Map<DayOfWeek, TextField> cierres = new EnumMap<>(DayOfWeek.class);
    private Contexto ctx;

    @Override
    public void inicializar(Contexto ctx) {
        this.ctx = ctx;
        tipoNegocio.setConverter(new StringConverter<>() {
            @Override
            public String toString(String tipo) {
                return tipo == null ? "" : CatalogoService.NOMBRE_TIPO.getOrDefault(tipo, tipo);
            }

            @Override
            public String fromString(String entrada) {
                return null;
            }
        });
        tipoNegocio.getItems().setAll(List.of("PELUQUERIA", "CLINICA", "TALLER", "GENERAL"));

        // Al cambiar de tipo, proponer la etiqueta típica salvo que el usuario ya haya escrito la suya.
        tipoNegocio.valueProperty().addListener((obs, antes, ahora) -> {
            if (antes != null && ahora != null && (etiquetaField.getText().isBlank()
                    || CatalogoService.ETIQUETA_TIPO.containsValue(etiquetaField.getText()))) {
                etiquetaField.setText(CatalogoService.ETIQUETA_TIPO.get(ahora));
            }
        });
        construirFilasDeHorario();
        refrescar();
    }

    @Override
    public void refrescar() {
        Tareas.ejecutar(() -> new Valores(
                ctx.catalogo().leerConfiguracion(CatalogoService.CLAVE_TIPO_NEGOCIO, "GENERAL"),
                ctx.catalogo().leerConfiguracion(CatalogoService.CLAVE_ETIQUETA_DATO_EXTRA, "Notas especiales"),
                ctx.catalogo().leerHorario()), valores -> {
            tipoNegocio.setValue(valores.tipo());
            etiquetaField.setText(valores.etiqueta());
            mostrarHorario(valores.horario());
            actualizarResumen();
        });
    }

    @FXML
    private void guardar() {
        HorarioNegocio horario;
        try {
            horario = horarioDesdeFormulario();
        } catch (ReglaNegocioException e) {
            Tareas.mostrarError(e);
            return;
        }
        String tipo = tipoNegocio.getValue();
        String etiqueta = etiquetaField.getText();

        Tareas.ejecutar(() -> {
            ctx.catalogo().guardarConfiguracion(CatalogoService.CLAVE_TIPO_NEGOCIO, tipo);
            ctx.catalogo().guardarConfiguracion(CatalogoService.CLAVE_ETIQUETA_DATO_EXTRA, etiqueta);
            ctx.catalogo().guardarHorario(horario);
            return null;
        }, ignorado -> {
            Avisos.ok("Ajustes guardados");
            actualizarResumen();
        });
    }

    @FXML
    private void cargarEjemplos() {
        String tipo = tipoNegocio.getValue();
        Tareas.ejecutar(() -> ctx.catalogo().sembrarEjemplos(tipo), cargados -> {
            if (cargados) {
                Avisos.ok("Ejemplos cargados. Puedes editarlos o borrarlos cuando quieras.");
                refrescar();
            } else {
                Tareas.mostrarError(new ReglaNegocioException(
                        "Ya tienes servicios o profesionales cargados, así que no añadimos ejemplos."));
            }
        });
    }

    @FXML
    private void crearCopia() {
        FileChooser selector = selectorCopia("Guardar copia cifrada");
        selector.setInitialFileName("citavex-" + LocalDate.now() + ".cvx");
        File destino = selector.showSaveDialog(horarioBox.getScene().getWindow());
        if (destino == null) {
            return;
        }
        pedirClave("Cifrar copia", "Usa al menos 12 caracteres y conserva la contraseña.", true)
                .ifPresent(clave -> Tareas.ejecutar(() -> {
                    try {
                        ctx.copias().crear(destino.toPath(), clave);
                        return null;
                    } finally {
                        Arrays.fill(clave, '\0');
                    }
                }, ignorado -> Avisos.ok("Copia cifrada guardada")));
    }

    @FXML
    private void recuperarCopia() {
        File origen = selectorCopia("Abrir copia cifrada").showOpenDialog(horarioBox.getScene().getWindow());
        if (origen == null) {
            return;
        }
        ButtonType restaurar = new ButtonType("Recuperar y cerrar", ButtonBar.ButtonData.OK_DONE);
        Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION,
                "Al volver a abrir CitaVex verás los datos de la copia. La base actual se conservará en su archivo.",
                restaurar, ButtonType.CANCEL);
        confirmar.initOwner(horarioBox.getScene().getWindow());
        confirmar.setTitle("Recuperar copia");
        confirmar.setHeaderText("¿Usar la copia " + origen.getName() + "?");
        Estilos.aplicar(confirmar);
        if (confirmar.showAndWait().orElse(ButtonType.CANCEL) != restaurar) {
            return;
        }
        pedirClave("Recuperar copia", "Escribe la contraseña usada al crear la copia.", false)
                .ifPresent(clave -> recuperarCopia(origen, clave));
    }

    private void recuperarCopia(File origen, char[] clave) {
        Alert progreso = new Alert(Alert.AlertType.NONE);
        progreso.initOwner(horarioBox.getScene().getWindow());
        progreso.setTitle("Recuperar copia");
        progreso.setHeaderText("Comprobando y recuperando los datos");
        progreso.setGraphic(new ProgressIndicator());
        progreso.setOnCloseRequest(evento -> evento.consume());
        Estilos.aplicar(progreso);
        progreso.show();

        Tareas.ejecutar(() -> {
            try {
                ctx.copias().recuperarParaReinicio(origen.toPath(), clave);
                return null;
            } finally {
                Arrays.fill(clave, '\0');
            }
        }, ignorado -> {
            Alert lista = new Alert(Alert.AlertType.INFORMATION,
                    "Vuelve a abrir CitaVex para trabajar con los datos recuperados.",
                    new ButtonType("Cerrar CitaVex", ButtonBar.ButtonData.OK_DONE));
            lista.initOwner(horarioBox.getScene().getWindow());
            lista.setTitle("Copia recuperada");
            lista.setHeaderText("La copia está lista");
            Estilos.aplicar(lista);
            lista.showAndWait();
            Platform.exit();
        }, () -> {
            progreso.setOnCloseRequest(null);
            progreso.setResult(ButtonType.CLOSE);
        });
    }

    private FileChooser selectorCopia(String titulo) {
        FileChooser selector = new FileChooser();
        selector.setTitle(titulo);
        selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Copia CitaVex", "*.cvx"));
        return selector;
    }

    private java.util.Optional<char[]> pedirClave(String titulo, String ayuda, boolean confirmar) {
        Dialog<char[]> dialogo = new Dialog<>();
        dialogo.initOwner(horarioBox.getScene().getWindow());
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(ayuda);
        PasswordField clave = new PasswordField();
        clave.setPromptText("Contraseña");
        VBox contenido = new VBox(10, new Label("Contraseña"), clave);
        PasswordField repetida = new PasswordField();
        if (confirmar) {
            contenido.getChildren().addAll(new Label("Repite la contraseña"), repetida);
        }
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialogo.getDialogPane().lookupButton(ButtonType.OK).disableProperty().bind(confirmar
                ? clave.lengthProperty().lessThan(12).or(clave.textProperty().isNotEqualTo(repetida.textProperty()))
                : clave.textProperty().isEmpty());
        dialogo.setResultConverter(boton -> boton == ButtonType.OK ? clave.getText().toCharArray() : null);
        Estilos.aplicar(dialogo);
        try {
            return dialogo.showAndWait();
        } finally {
            clave.clear();
            repetida.clear();
        }
    }

    // ------------------------------------------------------------ horario

    /** Una fila por día: casilla de «abierto», hora de apertura y hora de cierre. */
    private void construirFilasDeHorario() {
        horarioBox.getChildren().clear();
        for (DayOfWeek dia : DayOfWeek.values()) {
            CheckBox abierto = new CheckBox();
            abierto.setPrefWidth(30);
            Label nombre = new Label(NOMBRE_DIA.get(dia));
            nombre.setMinWidth(110);
            nombre.getStyleClass().add("formulario");
            TextField apertura = new TextField();
            apertura.setPromptText("09:00");
            apertura.setPrefWidth(90);
            TextField cierre = new TextField();
            cierre.setPromptText("20:00");
            cierre.setPrefWidth(90);
            // Un día cerrado no necesita horas: se deshabilitan sus campos.
            apertura.disableProperty().bind(abierto.selectedProperty().not());
            cierre.disableProperty().bind(abierto.selectedProperty().not());

            abiertos.put(dia, abierto);
            aperturas.put(dia, apertura);
            cierres.put(dia, cierre);
            HBox fila = new HBox(12, abierto, nombre, apertura, new Label("a"), cierre);
            fila.setPadding(new Insets(2, 0, 2, 0));
            horarioBox.getChildren().add(fila);
        }
    }

    private void mostrarHorario(HorarioNegocio horario) {
        for (DayOfWeek dia : DayOfWeek.values()) {
            HorarioNegocio.Franja franja = horario.de(dia).orElse(null);
            abiertos.get(dia).setSelected(franja != null);
            aperturas.get(dia).setText(franja == null ? "" : franja.apertura().format(HORA));
            cierres.get(dia).setText(franja == null ? "" : franja.cierre().format(HORA));
        }
    }

    private HorarioNegocio horarioDesdeFormulario() {
        Map<DayOfWeek, HorarioNegocio.Franja> franjas = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            if (!abiertos.get(dia).isSelected()) {
                continue;
            }
            try {
                franjas.put(dia, new HorarioNegocio.Franja(
                        LocalTime.parse(aperturas.get(dia).getText().strip(), HORA),
                        LocalTime.parse(cierres.get(dia).getText().strip(), HORA)));
            } catch (RuntimeException e) {
                throw new ReglaNegocioException("Revisa el horario del " + NOMBRE_DIA.get(dia).toLowerCase()
                        + ": usa HH:mm y un cierre posterior a la apertura");
            }
        }
        if (franjas.isEmpty()) {
            throw new ReglaNegocioException("Abre al menos un día de la semana");
        }
        return new HorarioNegocio(franjas);
    }

    private void actualizarResumen() {
        String nombre = CatalogoService.NOMBRE_TIPO.getOrDefault(tipoNegocio.getValue(), "Tu negocio");
        StringBuilder dias = new StringBuilder();
        for (DayOfWeek dia : DayOfWeek.values()) {
            if (abiertos.get(dia).isSelected()) {
                if (!dias.isEmpty()) {
                    dias.append(", ");
                }
                dias.append(NOMBRE_DIA.get(dia).substring(0, 2).toLowerCase());
            }
        }
        resumenLabel.setText(nombre + " · abierto: " + (dias.isEmpty() ? "ningún día" : dias));
    }

    private record Valores(String tipo, String etiqueta, HorarioNegocio horario) {
    }
}
