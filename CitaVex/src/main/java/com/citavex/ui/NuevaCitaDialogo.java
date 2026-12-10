package com.citavex.ui;

import com.citavex.model.Cita;
import com.citavex.model.Cliente;
import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.geometry.Insets;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Diálogo guiado para agendar o reprogramar. Pasos: cliente, servicio, profesional, día y hora.
 * Las horas se calculan en tiempo real según la duración del servicio y el horario del negocio.
 */
final class NuevaCitaDialogo {

    /** Datos ya cargados en segundo plano para rellenar el diálogo sin bloquear la interfaz. */
    record Catalogos(List<Cliente> clientes, List<Servicio> servicios, List<Recurso> recursos) {
    }

    record Resultado(long clienteId, long servicioId, long recursoId, LocalDateTime inicio, String notas) {
    }

    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Contexto ctx;
    private final Catalogos cat;
    private final Cita existente;
    private final Dialog<ButtonType> dialogo = new Dialog<>();
    private final Button botonOk;

    private final ObservableList<Cliente> todosClientes;
    private final FilteredList<Cliente> clientesFiltrados;
    private final ListView<Cliente> listaClientes = new ListView<>();
    private final TextField buscar = new TextField();
    private final Label clienteElegidoLabel = new Label();
    private final VBox altaCliente = new VBox(8);
    private final TextField nuevoNombre = new TextField();
    private final TextField nuevoTelefono = new TextField();
    private Cliente clienteElegido;

    private final ToggleGroup grupoServicios = new ToggleGroup();
    private final ToggleGroup grupoRecursos = new ToggleGroup();
    private final FlowPane filaServicios = new FlowPane(8, 8);
    private final FlowPane filaRecursos = new FlowPane(8, 8);
    private final DatePicker dia = new DatePicker(LocalDate.now());
    private final VBox filaHoras = new VBox(8);
    private final TextField horaManual = new TextField();
    private final TextField notas = new TextField();
    private final Label resumen = new Label();
    private int version;
    private int versionClientes;

    NuevaCitaDialogo(Contexto ctx, Catalogos cat, Cita existente, LocalDateTime sugerido, Long recursoSugerido) {
        this.ctx = ctx;
        this.cat = cat;
        this.existente = existente;

        todosClientes = FXCollections.observableArrayList(cat.clientes());
        clientesFiltrados = new FilteredList<>(todosClientes, c -> true);

        dialogo.setTitle("Citavex");
        dialogo.setHeaderText(null);
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        Estilos.aplicar(dialogo);
        // El contenido se desplaza si no cabe en la pantalla; así siempre se ven los botones de Aceptar y Cancelar.
        ScrollPane desplazable = new ScrollPane(construirContenido());
        desplazable.setFitToWidth(true);
        desplazable.setMaxHeight(600);
        desplazable.setStyle("-fx-background-color: transparent; -fx-background: white;");
        dialogo.getDialogPane().setContent(desplazable);
        dialogo.getDialogPane().setPrefWidth(860);

        botonOk = (Button) dialogo.getDialogPane().lookupButton(ButtonType.OK);
        botonOk.setText(existente == null ? "Agendar cita" : "Guardar cambios");
        botonOk.getStyleClass().add("boton-primario");

        preseleccionar(sugerido, recursoSugerido);
        escuchar();
        Estilos.noRecortar(dialogo.getDialogPane());
        recalcularHoras();
    }

    Optional<Resultado> esperar() {
        if (dialogo.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return Optional.empty();
        }
        Servicio servicio = servicioActual();
        Recurso recurso = recursoActual();
        Optional<LocalTime> hora = Formularios.parsearHora(horaManual.getText());
        long clienteId = existente != null ? existente.clienteId() : clienteElegido.id();
        return Optional.of(new Resultado(
                clienteId,
                servicio.id(),
                recurso.id(),
                LocalDateTime.of(dia.getValue(), hora.orElseThrow()),
                notas.getText()));
    }

    // ------------------------------------------------------------- construcción

    private VBox construirContenido() {
        Label titulo = new Label(existente == null ? "Nueva cita" : "Reprogramar cita");
        titulo.getStyleClass().add("titulo-dialogo");

        VBox agenda = columnaAgenda();
        HBox cuerpo = new HBox(28, columnaCliente(), agenda);
        HBox.setHgrow(agenda, Priority.ALWAYS);

        notas.setPromptText("Opcional: motivo, preferencias…");
        VBox pie = new VBox(10,
                paso("Notas"), notas,
                resumen);
        resumen.getStyleClass().add("resumen");
        resumen.setWrapText(true);

        VBox raiz = new VBox(18, titulo, cuerpo, pie);
        raiz.setPadding(new Insets(4));
        return raiz;
    }

    private VBox columnaCliente() {
        VBox columna = new VBox(10);
        columna.setPrefWidth(290);
        columna.getChildren().add(paso("1 · Cliente"));

        if (existente != null) {
            clienteElegidoLabel.setText(cat.clientes().stream()
                    .filter(c -> c.id() == existente.clienteId())
                    .map(Cliente::nombre)
                    .findFirst().orElse("Cliente"));
            clienteElegidoLabel.getStyleClass().add("cliente-fijo");
            columna.getChildren().add(clienteElegidoLabel);
            return columna;
        }

        buscar.setPromptText("Buscar por nombre o teléfono…");
        listaClientes.setItems(clientesFiltrados);
        listaClientes.setPrefHeight(170);
        listaClientes.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Cliente c, boolean vacio) {
                super.updateItem(c, vacio);
                if (vacio || c == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label nombre = new Label(c.nombre());
                nombre.getStyleClass().add("fila-titulo");
                Label telefono = new Label(c.telefono() == null ? "Sin teléfono" : c.telefono());
                telefono.getStyleClass().add("fila-sub");
                setGraphic(new VBox(1, nombre, telefono));
                setText(null);
            }
        });
        listaClientes.setPlaceholder(new Label("Ningún cliente coincide. Crea uno nuevo abajo."));

        Button nuevo = new Button("+ Nuevo cliente");
        nuevo.getStyleClass().add("boton-suave");
        nuevo.setMaxWidth(Double.MAX_VALUE);
        nuevo.setOnAction(e -> {
            boolean mostrar = !altaCliente.isVisible();
            altaCliente.setVisible(mostrar);
            altaCliente.setManaged(mostrar);
            if (mostrar) {
                nuevoNombre.requestFocus();
            }
        });

        nuevoNombre.setPromptText("Nombre completo");
        nuevoTelefono.setPromptText("Teléfono (opcional)");
        Button crear = new Button("Crear y elegir");
        crear.getStyleClass().add("boton-primario");
        crear.setOnAction(e -> crearCliente());
        altaCliente.getChildren().addAll(nuevoNombre, nuevoTelefono, crear);
        altaCliente.getStyleClass().add("alta-cliente");
        altaCliente.setVisible(false);
        altaCliente.setManaged(false);

        clienteElegidoLabel.getStyleClass().add("cliente-elegido");
        clienteElegidoLabel.setText("Ningún cliente elegido");

        columna.getChildren().addAll(buscar, listaClientes, nuevo, altaCliente, clienteElegidoLabel);
        return columna;
    }

    private VBox columnaAgenda() {
        VBox columna = new VBox(12);

        if (existente == null) {
            columna.getChildren().addAll(paso("2 · Servicio"), filaServicios);
            for (Servicio s : cat.servicios()) {
                ToggleButton b = chip(s.nombre() + "\n" + s.duracionMinutos() + " min · "
                        + s.precioBase().toPlainString() + " €");
                b.setUserData(s);
                b.setToggleGroup(grupoServicios);
                filaServicios.getChildren().add(b);
            }
        }

        columna.getChildren().addAll(paso("3 · Profesional o recurso"), filaRecursos);
        for (Recurso r : cat.recursos()) {
            ToggleButton b = chip(r.nombre());
            b.setUserData(r);
            b.setToggleGroup(grupoRecursos);
            filaRecursos.getChildren().add(b);
        }

        dia.setPrefWidth(220);
        horaManual.setPrefWidth(90);
        horaManual.setPromptText("HH:mm");
        columna.getChildren().addAll(
                paso("4 · Día"), dia,
                paso("5 · Hora"), filaHoras,
                new HBox(8, new Label("O escribe otra hora:"), horaManual));
        return columna;
    }

    // ---------------------------------------------------------------- lógica

    private void preseleccionar(LocalDateTime sugerido, Long recursoSugerido) {
        if (existente != null) {
            cat.recursos().stream()
                    .filter(r -> r.id() == existente.recursoId())
                    .findFirst()
                    .ifPresent(r -> seleccionar(grupoRecursos, r));
            dia.setValue(existente.inicio().toLocalDate());
            horaManual.setText(existente.inicio().format(HORA));
            return;
        }
        if (!cat.servicios().isEmpty() && grupoServicios.getToggles().size() > 0) {
            grupoServicios.selectToggle(grupoServicios.getToggles().get(0));
        }
        if (recursoSugerido != null) {
            cat.recursos().stream()
                    .filter(r -> recursoSugerido.equals(r.id()))
                    .findFirst()
                    .ifPresent(r -> seleccionar(grupoRecursos, r));
        }
        if (grupoRecursos.getSelectedToggle() == null && grupoRecursos.getToggles().size() > 0) {
            grupoRecursos.selectToggle(grupoRecursos.getToggles().get(0));
        }
        if (sugerido != null) {
            dia.setValue(sugerido.toLocalDate());
            horaManual.setText(sugerido.format(HORA));
        }
    }

    private void escuchar() {
        grupoServicios.selectedToggleProperty().addListener((o, a, b) -> recalcularHoras());
        grupoRecursos.selectedToggleProperty().addListener((o, a, b) -> recalcularHoras());
        dia.valueProperty().addListener((o, a, b) -> recalcularHoras());
        horaManual.textProperty().addListener((o, a, b) -> actualizar());
        notas.textProperty().addListener((o, a, b) -> actualizar());

        buscar.textProperty().addListener((o, a, texto) -> buscarClientes(texto == null ? "" : texto));
        // Solo se toma una selección real: al repoblar la lista, JavaFX deselecciona y no debe borrar la elección.
        listaClientes.getSelectionModel().selectedItemProperty().addListener((o, a, cliente) -> {
            if (cliente != null) {
                clienteElegido = cliente;
                clienteElegidoLabel.setText("Cliente: " + cliente.nombre());
                actualizar();
            }
        });
    }

    /** Busca en la base de datos y descarta respuestas que llegan tarde para una búsqueda anterior. */
    private void buscarClientes(String texto) {
        int esta = ++versionClientes;
        Tareas.ejecutar(() -> ctx.catalogo().buscarClientes(texto), resultados -> {
            if (esta == versionClientes) {
                todosClientes.setAll(resultados);
            }
        });
    }

    private String nombreCliente() {
        if (existente != null) {
            return cat.clientes().stream()
                    .filter(c -> c.id() == existente.clienteId())
                    .map(Cliente::nombre)
                    .findFirst().orElse("Cliente");
        }
        return clienteElegido == null ? null : clienteElegido.nombre();
    }

    private void crearCliente() {
        String nombre = nuevoNombre.getText();
        String telefono = nuevoTelefono.getText();
        Tareas.ejecutar(() -> ctx.catalogo().guardarCliente(new Cliente(null, nombre, telefono, null, null, null)),
                creado -> {
                    clienteElegido = creado;
                    clienteElegidoLabel.setText("Cliente: " + creado.nombre());
                    buscar.clear();
                    buscarClientes("");
                    altaCliente.setVisible(false);
                    altaCliente.setManaged(false);
                    nuevoNombre.clear();
                    nuevoTelefono.clear();
                });
    }

    /** Recalcula las horas libres en segundo plano; descarta resultados obsoletos. */
    private void recalcularHoras() {
        Servicio servicio = servicioActual();
        Recurso recurso = recursoActual();
        LocalDate dia = this.dia.getValue();
        if (servicio == null || recurso == null || dia == null) {
            filaHoras.getChildren().clear();
            actualizar();
            return;
        }
        int esta = ++version;
        Long excluir = existente == null ? null : existente.id();
        Tareas.ejecutar(() -> ctx.citas().horasLibres(recurso.id(), dia, servicio.duracionMinutos(), excluir),
                libres -> {
                    if (esta == version) {
                        pintarHoras(libres);
                    }
                });
    }

    private void pintarHoras(List<LocalTime> libres) {
        filaHoras.getChildren().clear();
        if (libres.isEmpty()) {
            Label vacio = new Label("Sin huecos este día con este servicio. Prueba otro día o profesional.");
            vacio.getStyleClass().add("aviso-vacio");
            vacio.setWrapText(true);
            vacio.setMaxWidth(380);
            filaHoras.getChildren().add(vacio);
            actualizar();
            return;
        }
        // Mañana y tarde en secciones, con una única selección entre ambas.
        ToggleGroup grupoHoras = new ToggleGroup();
        List<ToggleButton> chips = new java.util.ArrayList<>();
        agregarSeccion("Mañana", libres.stream().filter(h -> h.getHour() < 13).toList(), grupoHoras, chips);
        agregarSeccion("Tarde", libres.stream().filter(h -> h.getHour() >= 13).toList(), grupoHoras, chips);

        String actual = horaManual.getText() == null ? "" : horaManual.getText().strip();
        boolean encontrada = false;
        for (ToggleButton chip : chips) {
            if (chip.getText().equals(actual)) {
                chip.setSelected(true);
                encontrada = true;
            }
        }
        if (!encontrada) {
            horaManual.setText(libres.get(0).format(HORA));
            chips.get(0).setSelected(true);
        }
        actualizar();
    }

    /** Título con el número de huecos y los chips de esa franja del día. */
    private void agregarSeccion(String titulo, List<LocalTime> horas, ToggleGroup grupo, List<ToggleButton> chips) {
        if (horas.isEmpty()) {
            return;
        }
        Label cabecera = new Label(titulo + " · " + horas.size() + (horas.size() == 1 ? " hueco" : " huecos"));
        cabecera.getStyleClass().add("paso");
        FlowPane fila = new FlowPane(6, 6);
        for (LocalTime hora : horas) {
            ToggleButton chip = chip(hora.format(HORA));
            chip.getStyleClass().add("chip-hora");
            chip.setToggleGroup(grupo);
            chip.setOnAction(e -> horaManual.setText(hora.format(HORA)));
            fila.getChildren().add(chip);
            chips.add(chip);
        }
        filaHoras.getChildren().addAll(cabecera, fila);
    }

    private void actualizar() {
        Servicio servicio = servicioActual();
        Recurso recurso = recursoActual();
        LocalDate dia = this.dia.getValue();
        Optional<LocalTime> hora = Formularios.parsearHora(horaManual.getText());
        String cliente = nombreCliente();
        boolean valido = cliente != null && servicio != null && recurso != null && dia != null && hora.isPresent();
        botonOk.setDisable(!valido);

        if (!valido) {
            resumen.setText("Completa los pasos para ver el resumen de la cita.");
            return;
        }
        LocalTime fin = hora.get().plusMinutes(servicio.duracionMinutos());
        resumen.setText(cliente + " · " + servicio.nombre() + " con " + recurso.nombre()
                + " · " + DIA.format(dia) + ", de " + hora.get().format(HORA) + " a " + fin.format(HORA));
    }

    private Servicio servicioActual() {
        if (existente != null) {
            return cat.servicios().stream().filter(s -> s.id() == existente.servicioId()).findFirst().orElse(null);
        }
        Object dato = grupoServicios.getSelectedToggle() == null ? null
                : grupoServicios.getSelectedToggle().getUserData();
        return dato instanceof Servicio s ? s : null;
    }

    private Recurso recursoActual() {
        Object dato = grupoRecursos.getSelectedToggle() == null ? null
                : grupoRecursos.getSelectedToggle().getUserData();
        return dato instanceof Recurso r ? r : null;
    }

    private static void seleccionar(ToggleGroup grupo, Object dato) {
        grupo.getToggles().stream()
                .filter(t -> dato.equals(t.getUserData()))
                .findFirst()
                .ifPresent(grupo::selectToggle);
    }

    // ----------------------------------------------------------- componentes

    private static Label paso(String texto) {
        Label etiqueta = new Label(texto);
        etiqueta.getStyleClass().add("paso");
        return etiqueta;
    }

    private static ToggleButton chip(String texto) {
        ToggleButton boton = new ToggleButton(texto);
        boton.getStyleClass().add("chip");
        boton.setWrapText(true);
        boton.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        return boton;
    }
}
