package com.citavex.ui;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.util.StringConverter;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Utilidades compartidas por las vistas: columnas, combos, rejillas de formulario y horas. */
final class Formularios {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("H:mm");

    private Formularios() {
    }

    static <S> TableColumn<S, String> columna(String titulo, Function<S, String> valor, double ancho) {
        TableColumn<S, String> columna = new TableColumn<>(titulo);
        columna.setCellValueFactory(celda -> new ReadOnlyStringWrapper(valor.apply(celda.getValue())));
        columna.setPrefWidth(ancho);
        return columna;
    }

    static <T> ComboBox<T> combo(List<T> opciones, Function<T, String> texto) {
        ComboBox<T> combo = new ComboBox<>(FXCollections.observableArrayList(opciones));
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(T valor) {
                return valor == null ? "" : texto.apply(valor);
            }

            @Override
            public T fromString(String entrada) {
                return null;
            }
        });
        if (!opciones.isEmpty()) {
            combo.setValue(opciones.get(0));
        }
        return combo;
    }

    static GridPane rejilla(List<String> etiquetas, Node... controles) {
        GridPane rejilla = new GridPane();
        rejilla.setHgap(14);
        rejilla.setVgap(12);
        rejilla.getStyleClass().add("formulario");
        // Columna de etiquetas con ancho fijo: nunca se aplasta a "…"; la de campos ocupa el resto.
        ColumnConstraints etiquetasCol = new ColumnConstraints(140);
        etiquetasCol.setMinWidth(120);
        ColumnConstraints camposCol = new ColumnConstraints();
        camposCol.setHgrow(Priority.ALWAYS);
        rejilla.getColumnConstraints().addAll(etiquetasCol, camposCol);
        for (int i = 0; i < etiquetas.size(); i++) {
            rejilla.add(new Label(etiquetas.get(i)), 0, i);
            rejilla.add(controles[i], 1, i);
        }
        return rejilla;
    }

    static Dialog<ButtonType> dialogo(String titulo, Node contenido) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle("Citavex");
        dialogo.setHeaderText(titulo);
        dialogo.getDialogPane().setContent(contenido);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Estilos.aplicar(dialogo);
        return dialogo;
    }

    /** Acepta "9:00" o "09:00". */
    static Optional<LocalTime> parsearHora(String texto) {
        try {
            return Optional.of(LocalTime.parse(texto.strip(), HORA));
        } catch (DateTimeParseException | NullPointerException e) {
            return Optional.empty();
        }
    }

    static String aHora(LocalTime hora) {
        return hora.format(HORA);
    }
}
