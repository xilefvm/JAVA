package com.citavex.ui;

import com.citavex.model.Cita;
import com.citavex.model.EstadoCita;
import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import com.citavex.repository.CitaDetalle;
import com.citavex.repository.FiltroCitas;
import com.citavex.service.HorarioNegocio;
import com.citavex.service.NuevaCita;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.StackPane;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static com.citavex.model.EstadoCita.CANCELADA;
import static com.citavex.model.EstadoCita.CONFIRMADA;
import static com.citavex.model.EstadoCita.COMPLETADA;
import static com.citavex.model.EstadoCita.NO_ASISTIO;
import static com.citavex.model.EstadoCita.PROGRAMADA;

/** Agenda del día: línea de tiempo por profesional, navegación por días y acciones sobre la cita. */
public class AgendaController implements Vista {

    private static final Locale ES = Locale.forLanguageTag("es-ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    @FXML
    private Label tituloDia;
    @FXML
    private Label resumenDia;
    @FXML
    private StackPane contenedorLinea;
    @FXML
    private Label vacioLabel;
    @FXML
    private TextField textoFiltro;
    @FXML
    private ComboBox<EstadoCita> estadoFiltro;
    @FXML
    private ComboBox<Recurso> recursoFiltro;
    @FXML
    private Label detalleLabel;
    @FXML
    private Button btnReprogramar;
    @FXML
    private Button btnConfirmar;
    @FXML
    private Button btnCompletar;
    @FXML
    private Button btnNoAsistio;
    @FXML
    private Button btnCancelar;

    private Contexto ctx;
    private final LineaDeTiempo linea = new LineaDeTiempo();
    private LocalDate dia = LocalDate.now();
    private List<Recurso> recursos = List.of();
    private HorarioNegocio horario = HorarioNegocio.porDefecto();
    private List<CitaDetalle> cargadas = List.of();
    private CitaDetalle seleccion;
    private Long idPendienteSeleccion;

    @Override
    public void inicializar(Contexto ctx) {
        this.ctx = ctx;
        contenedorLinea.getChildren().add(0, linea);

        estadoFiltro.getItems().setAll(EstadoCita.values());
        estadoFiltro.setConverter(new StringConverter<>() {
            @Override
            public String toString(EstadoCita estado) {
                return estado == null ? "" : LineaDeTiempo.etiquetaEstado(estado);
            }

            @Override
            public EstadoCita fromString(String entrada) {
                return null;
            }
        });
        recursoFiltro.setConverter(new StringConverter<>() {
            @Override
            public String toString(Recurso recurso) {
                return recurso == null ? "" : recurso.nombre();
            }

            @Override
            public Recurso fromString(String entrada) {
                return null;
            }
        });

        linea.alSeleccionar(d -> {
            seleccion = d;
            linea.marcarSeleccion(d.cita().id());
            actualizarDetalle();
        });
        linea.alDobleClic(this::reprogramarCita);
        linea.alHueco(this::nuevaCitaEn);

        textoFiltro.textProperty().addListener((obs, antes, ahora) -> mostrarAgenda());
        recursoFiltro.valueProperty().addListener((obs, antes, ahora) -> mostrarAgenda());
        estadoFiltro.valueProperty().addListener((obs, antes, ahora) -> recargar());

        actualizarDetalle();
        // La carga de datos la dispara MainController al mostrar la pestaña (refrescar).
    }

    @Override
    public void accionPrincipal() {
        nuevaCitaEn(null, null);
    }

    @FXML
    private void nuevaCita() {
        nuevaCitaEn(null, sugerirInicio());
    }

    /**
     * Hora sugerida para una cita nueva: el día que se está viendo. Si es hoy, la próxima
     * franja de 15 minutos; si es otro día, las 09:00 (o la apertura si es posterior).
     */
    private LocalDateTime sugerirInicio() {
        LocalDateTime ahora = LocalDateTime.now();
        if (dia.equals(ahora.toLocalDate())) {
            LocalDateTime redondeada = ahora.truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
            int resto = redondeada.getMinute() % 15;
            return redondeada.plusMinutes(resto == 0 ? 15 : 15 - resto);
        }
        LocalTime apertura = horario.de(dia.getDayOfWeek()).map(HorarioNegocio.Franja::apertura)
                .orElse(LocalTime.of(9, 0));
        return LocalDateTime.of(dia, apertura.isAfter(LocalTime.of(9, 0)) ? apertura : LocalTime.of(9, 0));
    }

    @Override
    public void refrescar() {
        Tareas.ejecutar(() -> new Datos(
                ctx.catalogo().listarRecursos().stream().filter(Recurso::activo).toList(),
                ctx.catalogo().leerHorario()), datos -> {
            recursos = datos.recursos();
            horario = datos.horario();
            recursoFiltro.getItems().setAll(recursos);
            recargar();
        });
    }

    // ------------------------------------------------------------ navegación

    @FXML
    private void diaAnterior() {
        cambiarDia(dia.minusDays(1));
    }

    @FXML
    private void diaSiguiente() {
        cambiarDia(dia.plusDays(1));
    }

    @FXML
    private void hoy() {
        cambiarDia(LocalDate.now());
    }

    private void cambiarDia(LocalDate nuevo) {
        dia = nuevo;
        seleccion = null;
        recargar();
    }

    // ---------------------------------------------------------------- carga

    private void recargar() {
        FiltroCitas filtro = new FiltroCitas(dia, dia, estadoFiltro.getValue(), null, null);
        Tareas.ejecutar(() -> ctx.citas().buscar(filtro), lista -> {
            cargadas = lista;
            if (idPendienteSeleccion != null) {
                long id = idPendienteSeleccion;
                seleccion = lista.stream().filter(d -> d.cita().id() == id).findFirst().orElse(null);
                idPendienteSeleccion = null;
            } else if (seleccion != null) {
                long id = seleccion.cita().id();
                seleccion = lista.stream().filter(d -> d.cita().id() == id).findFirst().orElse(null);
            }
            mostrarAgenda();
            actualizarDetalle();
        });
    }

    private void mostrarAgenda() {
        String titulo = capitalizar(DIA.format(dia));
        tituloDia.setText(dia.equals(LocalDate.now()) ? titulo + " · hoy" : titulo);

        Recurso filtroRecurso = recursoFiltro.getValue();
        List<Recurso> columnas = filtroRecurso == null ? recursos
                : recursos.stream().filter(r -> r.id().equals(filtroRecurso.id())).toList();

        String texto = textoFiltro.getText() == null ? "" : textoFiltro.getText().strip().toLowerCase(Locale.ROOT);
        List<CitaDetalle> visibles = cargadas.stream()
                .filter(d -> texto.isEmpty() || d.clienteNombre().toLowerCase(Locale.ROOT).contains(texto))
                .toList();

        HorarioNegocio.Franja franja = horario.de(dia.getDayOfWeek()).orElse(HorarioNegocio.POR_DEFECTO);
        linea.mostrar(dia, franja.apertura(), franja.cierre(), columnas, visibles,
                seleccion == null ? null : seleccion.cita().id());

        actualizarResumen();
        boolean vacio = visibles.isEmpty();
        vacioLabel.setVisible(vacio);
        vacioLabel.setManaged(vacio);
        vacioLabel.setText(horario.de(dia.getDayOfWeek()).isEmpty()
                ? "Hoy el negocio está cerrado según tu horario. Puedes cambiarlo en Ajustes."
                : recursos.isEmpty()
                ? "Aún no tienes profesionales ni boxes. Añádelos en Catálogo para empezar."
                : texto.isEmpty() && estadoFiltro.getValue() == null
                ? "Día libre. Pulsa «Nueva cita» o haz clic en un hueco para agendar."
                : "Ninguna cita coincide con el filtro.");
    }

    private void actualizarResumen() {
        long activas = cargadas.stream().filter(d -> d.cita().estado().ocupaAgenda()).count();
        long confirmadas = cargadas.stream().filter(d -> d.cita().estado() == CONFIRMADA).count();
        long porConfirmar = cargadas.stream().filter(d -> d.cita().estado() == PROGRAMADA).count();
        resumenDia.setText(activas == 0 ? "Sin citas activas"
                : activas + (activas == 1 ? " cita" : " citas") + " · " + confirmadas + " confirmadas · "
                + porConfirmar + " por confirmar");
    }

    // -------------------------------------------------------------- acciones

    private void nuevaCitaEn(Recurso recurso, LocalDateTime inicio) {
        if (ctx == null) {
            return;
        }
        Tareas.ejecutar(this::cargarCatalogos, cat -> {
            Optional<NuevaCitaDialogo.Resultado> resultado = new NuevaCitaDialogo(
                    ctx, cat, null, inicio, recurso == null ? null : recurso.id()).esperar();
            resultado.ifPresent(datos -> programar(datos));
        });
    }

    private void programar(NuevaCitaDialogo.Resultado datos) {
        Tareas.ejecutar(() -> ctx.citas().programar(new NuevaCita(
                datos.clienteId(), datos.servicioId(), datos.recursoId(), datos.inicio(), datos.notas())),
                creada -> {
                    Avisos.ok("Cita agendada · " + creada.inicio().format(HORA));
                    dia = creada.inicio().toLocalDate();
                    idPendienteSeleccion = creada.id();
                    recargar();
                });
    }

    private void reprogramarCita(CitaDetalle objetivo) {
        seleccion = objetivo;
        Tareas.ejecutar(this::cargarCatalogos, cat -> {
            Optional<NuevaCitaDialogo.Resultado> resultado = new NuevaCitaDialogo(
                    ctx, cat, objetivo.cita(), null, null).esperar();
            resultado.ifPresent(datos -> Tareas.ejecutar(() -> ctx.citas().reprogramar(
                    objetivo.cita().id(), datos.inicio(), datos.recursoId()), movida -> {
                        Avisos.ok("Cita reprogramada · " + movida.inicio().format(HORA));
                        dia = movida.inicio().toLocalDate();
                        idPendienteSeleccion = movida.id();
                        recargar();
                    }));
        });
    }

    @FXML
    private void reprogramarSeleccion() {
        if (seleccion != null) {
            reprogramarCita(seleccion);
        }
    }

    @FXML
    private void confirmar() {
        cambiarEstado(CONFIRMADA);
    }

    @FXML
    private void completar() {
        cambiarEstado(COMPLETADA);
    }

    @FXML
    private void noAsistio() {
        cambiarEstado(NO_ASISTIO);
    }

    @FXML
    private void cancelar() {
        if (seleccion == null) {
            return;
        }
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Cancelar la cita de " + seleccion.clienteNombre() + "? El hueco quedará libre.",
                ButtonType.YES, ButtonType.NO);
        confirmacion.setHeaderText(null);
        confirmacion.setTitle("Citavex");
        Estilos.aplicar(confirmacion);
        if (confirmacion.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            cambiarEstado(CANCELADA);
        }
    }

    private void cambiarEstado(EstadoCita destino) {
        if (seleccion == null) {
            return;
        }
        long citaId = seleccion.cita().id();
        Tareas.ejecutar(() -> ctx.citas().cambiarEstado(citaId, destino), actualizada -> {
            Avisos.ok(mensajeEstado(destino));
            recargar();
        });
    }

    // ------------------------------------------------------------- estado UI

    private void actualizarDetalle() {
        if (seleccion == null) {
            detalleLabel.setText("Selecciona una cita para ver sus acciones");
        } else {
            Cita cita = seleccion.cita();
            detalleLabel.setText(seleccion.clienteNombre() + " · " + seleccion.servicioNombre() + " · "
                    + cita.inicio().format(HORA) + "–" + cita.fin().format(HORA) + " · "
                    + LineaDeTiempo.etiquetaEstado(cita.estado()));
        }
        EstadoCita estado = seleccion == null ? null : seleccion.cita().estado();
        boolean activa = estado == PROGRAMADA || estado == CONFIRMADA;
        btnReprogramar.setDisable(!activa);
        btnConfirmar.setDisable(estado != PROGRAMADA);
        btnCompletar.setDisable(!activa);
        btnNoAsistio.setDisable(!activa);
        btnCancelar.setDisable(!activa);
        btnCancelar.setTooltip(new Tooltip("Cancela la cita y libera el hueco"));
    }

    /** Se ejecuta en segundo plano: carga clientes, servicios y recursos activos para el diálogo. */
    private NuevaCitaDialogo.Catalogos cargarCatalogos() {
        return new NuevaCitaDialogo.Catalogos(
                ctx.catalogo().buscarClientes(""),
                ctx.catalogo().listarServicios().stream().filter(Servicio::activo).toList(),
                ctx.catalogo().listarRecursos().stream().filter(Recurso::activo).toList());
    }

    private static String mensajeEstado(EstadoCita destino) {
        return switch (destino) {
            case CONFIRMADA -> "Cita confirmada";
            case COMPLETADA -> "Cita completada";
            case NO_ASISTIO -> "Marcada como no asistió";
            case CANCELADA -> "Cita cancelada · hueco libre";
            case PROGRAMADA -> "Cita programada";
        };
    }

    private static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    private record Datos(List<Recurso> recursos, HorarioNegocio horario) {
    }
}
