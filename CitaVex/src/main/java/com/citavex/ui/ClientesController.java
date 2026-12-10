package com.citavex.ui;

import com.citavex.model.Cliente;
import com.citavex.repository.CitaDetalle;
import com.citavex.repository.FiltroCitas;
import com.citavex.service.CatalogoService;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;

/** Clientes: búsqueda, ficha editable e historial de citas de cada cliente. */
public class ClientesController implements Vista {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    private TextField buscarField;
    @FXML
    private ListView<Cliente> lista;
    @FXML
    private Label cabecera;
    @FXML
    private TextField nombreField;
    @FXML
    private TextField telefonoField;
    @FXML
    private TextField emailField;
    @FXML
    private TextArea notasArea;
    @FXML
    private Label datoExtraLabel;
    @FXML
    private TextField datoExtraField;
    @FXML
    private ListView<CitaDetalle> historial;

    private Contexto ctx;
    private Cliente enEdicion;
    private Long idSeleccionarTrasBuscar;

    @Override
    public void inicializar(Contexto ctx) {
        this.ctx = ctx;

        lista.setCellFactory(v -> new ListCell<>() {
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
                Label contacto = new Label(textoContacto(c));
                contacto.getStyleClass().add("fila-sub");
                setGraphic(new VBox(2, nombre, contacto));
                setText(null);
            }
        });
        lista.setPlaceholder(new Label("Aún no tienes clientes.\nPulsa «+ Nuevo cliente» para añadir el primero."));

        historial.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(CitaDetalle d, boolean vacio) {
                super.updateItem(d, vacio);
                if (vacio || d == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label cuando = new Label(d.cita().inicio().format(FECHA));
                cuando.getStyleClass().add("fila-titulo");
                Label que = new Label(d.servicioNombre() + " · " + d.recursoNombre() + " · "
                        + LineaDeTiempo.etiquetaEstado(d.cita().estado()));
                que.getStyleClass().add("fila-sub");
                setGraphic(new VBox(2, cuando, que));
                setText(null);
            }
        });
        historial.setPlaceholder(new Label("Sin citas todavía."));

        lista.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                cargarEnFormulario(ahora);
            }
        });
        buscarField.textProperty().addListener((obs, antes, ahora) -> buscar());

        nuevo();
        refrescar();
    }

    @Override
    public void accionPrincipal() {
        nuevo();
        nombreField.requestFocus();
    }

    @Override
    public void refrescar() {
        Tareas.ejecutar(() -> ctx.catalogo().leerConfiguracion(
                CatalogoService.CLAVE_ETIQUETA_DATO_EXTRA, "Dato extra"),
                etiqueta -> datoExtraLabel.setText(etiqueta + ":"));
        buscar();
    }

    @FXML
    private void nuevo() {
        enEdicion = null;
        lista.getSelectionModel().clearSelection();
        historial.getItems().clear();
        nombreField.clear();
        telefonoField.clear();
        emailField.clear();
        notasArea.clear();
        datoExtraField.clear();
        cabecera.setText("Nuevo cliente");
    }

    @FXML
    private void guardar() {
        Cliente cliente = new Cliente(
                enEdicion == null ? null : enEdicion.id(),
                nombreField.getText(),
                telefonoField.getText(),
                emailField.getText(),
                notasArea.getText(),
                datoExtraField.getText());

        Tareas.ejecutar(() -> ctx.catalogo().guardarCliente(cliente), guardado -> {
            Avisos.ok(enEdicion == null ? "Cliente creado" : "Cambios guardados");
            idSeleccionarTrasBuscar = guardado.id();
            enEdicion = guardado;
            buscar();
        });
    }

    private void buscar() {
        String texto = buscarField.getText();
        Tareas.ejecutar(() -> ctx.catalogo().buscarClientes(texto), clientes -> {
            lista.getItems().setAll(clientes);
            if (idSeleccionarTrasBuscar != null) {
                long id = idSeleccionarTrasBuscar;
                clientes.stream().filter(c -> c.id() == id).findFirst()
                        .ifPresent(c -> lista.getSelectionModel().select(c));
                idSeleccionarTrasBuscar = null;
            }
        });
    }

    private void cargarEnFormulario(Cliente cliente) {
        enEdicion = cliente;
        cabecera.setText(cliente.nombre());
        nombreField.setText(cliente.nombre());
        telefonoField.setText(valorOVacio(cliente.telefono()));
        emailField.setText(valorOVacio(cliente.email()));
        notasArea.setText(valorOVacio(cliente.notas()));
        datoExtraField.setText(valorOVacio(cliente.datoExtra()));
        cargarHistorial(cliente.id());
    }

    private void cargarHistorial(long clienteId) {
        Tareas.ejecutar(() -> ctx.citas().buscar(new FiltroCitas(null, null, null, null, clienteId)),
                citas -> {
                    java.util.List<CitaDetalle> ordenadas = new java.util.ArrayList<>(citas);
                    ordenadas.sort(java.util.Comparator.comparing((CitaDetalle d) -> d.cita().inicio()).reversed());
                    historial.getItems().setAll(ordenadas);
                });
    }

    private static String textoContacto(Cliente c) {
        if (c.telefono() != null && c.email() != null) {
            return c.telefono() + " · " + c.email();
        }
        if (c.telefono() != null) {
            return c.telefono();
        }
        return c.email() != null ? c.email() : "Sin datos de contacto";
    }

    private static String valorOVacio(String valor) {
        return valor == null ? "" : valor;
    }
}
