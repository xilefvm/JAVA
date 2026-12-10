package com.citavex.ui;

import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import com.citavex.model.TipoRecurso;
import com.citavex.service.ReglaNegocioException;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.math.BigDecimal;

/** Catálogo de servicios y de profesionales, boxes y sillones. */
public class CatalogoController implements Vista {

    @FXML
    private TableView<Servicio> tablaServicios;
    @FXML
    private TextField sNombre;
    @FXML
    private TextField sDuracion;
    @FXML
    private TextField sPrecio;
    @FXML
    private TextField sCategoria;
    @FXML
    private CheckBox sActivo;
    @FXML
    private Label sCabecera;

    @FXML
    private TableView<Recurso> tablaRecursos;
    @FXML
    private TextField rNombre;
    @FXML
    private ComboBox<TipoRecurso> rTipo;
    @FXML
    private CheckBox rActivo;
    @FXML
    private Label rCabecera;

    private Contexto ctx;
    private Servicio servicioEdicion;
    private Recurso recursoEdicion;

    @Override
    public void inicializar(Contexto ctx) {
        this.ctx = ctx;
        rTipo.setConverter(new StringConverter<>() {
            @Override
            public String toString(TipoRecurso tipo) {
                return tipo == null ? "" : etiquetaTipo(tipo);
            }

            @Override
            public TipoRecurso fromString(String entrada) {
                return null;
            }
        });
        rTipo.getItems().setAll(TipoRecurso.values());

        tablaServicios.getColumns().setAll(
                Formularios.columna("Servicio", Servicio::nombre, 190),
                Formularios.columna("Categoría", Servicio::categoria, 120),
                Formularios.columna("Duración", s -> s.duracionMinutos() + " min", 90),
                Formularios.columna("Precio", s -> s.precioBase().toPlainString() + " €", 90),
                Formularios.columna("Estado", s -> s.activo() ? "Activo" : "Oculto", 80));
        tablaServicios.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                cargarServicio(ahora);
            }
        });

        tablaRecursos.getColumns().setAll(
                Formularios.columna("Nombre", Recurso::nombre, 200),
                Formularios.columna("Tipo", r -> etiquetaTipo(r.tipo()), 150),
                Formularios.columna("Estado", r -> r.activo() ? "Activo" : "Oculto", 90));
        tablaRecursos.getSelectionModel().selectedItemProperty().addListener((obs, antes, ahora) -> {
            if (ahora != null) {
                cargarRecurso(ahora);
            }
        });

        nuevoServicio();
        nuevoRecurso();
        refrescar();
    }

    @Override
    public void accionPrincipal() {
        nuevoServicio();
        sNombre.requestFocus();
    }

    @Override
    public void refrescar() {
        Tareas.ejecutar(() -> ctx.catalogo().listarServicios(),
                lista -> tablaServicios.getItems().setAll(lista));
        Tareas.ejecutar(() -> ctx.catalogo().listarRecursos(),
                lista -> tablaRecursos.getItems().setAll(lista));
    }

    // ------------------------------------------------------------ servicios

    @FXML
    private void nuevoServicio() {
        servicioEdicion = null;
        tablaServicios.getSelectionModel().clearSelection();
        sCabecera.setText("Nuevo servicio");
        sNombre.clear();
        sDuracion.setText("30");
        sPrecio.setText("0");
        sCategoria.clear();
        sActivo.setSelected(true);
    }

    @FXML
    private void guardarServicio() {
        int duracion;
        BigDecimal precio;
        try {
            duracion = Integer.parseInt(sDuracion.getText().strip());
            String textoPrecio = sPrecio.getText().isBlank() ? "0" : sPrecio.getText().strip().replace(',', '.');
            precio = new BigDecimal(textoPrecio);
        } catch (NumberFormatException e) {
            Tareas.mostrarError(new ReglaNegocioException(
                    "La duración debe ser un número de minutos y el precio un importe, por ejemplo 12,50"));
            return;
        }
        Servicio servicio = new Servicio(
                servicioEdicion == null ? null : servicioEdicion.id(),
                sNombre.getText(),
                duracion,
                precio,
                sCategoria.getText(),
                sActivo.isSelected());

        Tareas.ejecutar(() -> ctx.catalogo().guardarServicio(servicio), guardado -> {
            servicioEdicion = guardado;
            sCabecera.setText(guardado.nombre());
            Avisos.ok("Servicio guardado");
            refrescar();
        });
    }

    private void cargarServicio(Servicio servicio) {
        servicioEdicion = servicio;
        sCabecera.setText(servicio.nombre());
        sNombre.setText(servicio.nombre());
        sDuracion.setText(String.valueOf(servicio.duracionMinutos()));
        sPrecio.setText(servicio.precioBase().toPlainString());
        sCategoria.setText(servicio.categoria());
        sActivo.setSelected(servicio.activo());
    }

    // ------------------------------------------------------------- recursos

    @FXML
    private void nuevoRecurso() {
        recursoEdicion = null;
        tablaRecursos.getSelectionModel().clearSelection();
        rCabecera.setText("Nuevo profesional o puesto");
        rNombre.clear();
        rTipo.setValue(TipoRecurso.PROFESIONAL);
        rActivo.setSelected(true);
    }

    @FXML
    private void guardarRecurso() {
        Recurso recurso = new Recurso(
                recursoEdicion == null ? null : recursoEdicion.id(),
                rNombre.getText(),
                rTipo.getValue(),
                rActivo.isSelected());

        Tareas.ejecutar(() -> ctx.catalogo().guardarRecurso(recurso), guardado -> {
            recursoEdicion = guardado;
            rCabecera.setText(guardado.nombre());
            Avisos.ok("Profesional o puesto guardado");
            refrescar();
        });
    }

    private void cargarRecurso(Recurso recurso) {
        recursoEdicion = recurso;
        rCabecera.setText(recurso.nombre());
        rNombre.setText(recurso.nombre());
        rTipo.setValue(recurso.tipo());
        rActivo.setSelected(recurso.activo());
    }

    private static String etiquetaTipo(TipoRecurso tipo) {
        return switch (tipo) {
            case PROFESIONAL -> "Profesional";
            case BOX -> "Box";
            case SILLON -> "Sillón";
        };
    }
}
