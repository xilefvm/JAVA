package com.citavex.service;

import com.citavex.model.Cliente;
import com.citavex.model.Recurso;
import com.citavex.model.Servicio;
import com.citavex.repository.Repositorios;

import com.citavex.model.TipoRecurso;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Altas y ediciones de clientes, servicios, recursos y configuración del negocio. */
public final class CatalogoService {

    public static final String CLAVE_TIPO_NEGOCIO = "tipo_negocio";
    public static final String CLAVE_ETIQUETA_DATO_EXTRA = "etiqueta_dato_extra";
    public static final String CLAVE_BIENVENIDA = "bienvenida_completada";

    /** Tipos de negocio predefinidos y su nombre visible. */
    public static final Map<String, String> NOMBRE_TIPO = Map.of(
            "GENERAL", "Otro negocio",
            "PELUQUERIA", "Peluquería o estética",
            "CLINICA", "Clínica o consulta",
            "TALLER", "Taller o servicios técnicos");

    /** Etiqueta sugerida para el dato específico de cada tipo de negocio. */
    public static final Map<String, String> ETIQUETA_TIPO = Map.of(
            "GENERAL", "Notas especiales",
            "PELUQUERIA", "Notas de color",
            "CLINICA", "Historial clínico",
            "TALLER", "Matrícula");

    private static final int MAX_RESULTADOS_BUSQUEDA = 200;
    private static final int DURACION_MIN = 5;
    private static final int DURACION_MAX = 720;

    private final Repositorios repos;

    public CatalogoService(Repositorios repos) {
        this.repos = Objects.requireNonNull(repos, "repos");
    }

    // ------------------------------------------------------------- clientes

    public List<Cliente> buscarClientes(String texto) {
        return repos.clientes().buscar(texto == null ? "" : texto, MAX_RESULTADOS_BUSQUEDA);
    }

    public Cliente guardarCliente(Cliente cliente) {
        Objects.requireNonNull(cliente, "cliente");
        String nombre = obligatorio(cliente.nombre(), "El nombre del cliente es obligatorio");
        String email = opcional(cliente.email());
        if (email != null && (!email.contains("@") || email.contains(" "))) {
            throw new ReglaNegocioException("El email no tiene un formato válido");
        }
        Cliente limpio = new Cliente(
                cliente.id(),
                nombre,
                opcional(cliente.telefono()),
                email,
                opcional(cliente.notas()),
                opcional(cliente.datoExtra()));
        return repos.clientes().guardar(limpio);
    }

    // ------------------------------------------------------------- servicios

    public List<Servicio> listarServicios() {
        return repos.servicios().listar();
    }

    public Servicio guardarServicio(Servicio servicio) {
        Objects.requireNonNull(servicio, "servicio");
        String nombre = obligatorio(servicio.nombre(), "El nombre del servicio es obligatorio");
        if (servicio.duracionMinutos() < DURACION_MIN || servicio.duracionMinutos() > DURACION_MAX) {
            throw new ReglaNegocioException("La duración debe estar entre " + DURACION_MIN
                    + " y " + DURACION_MAX + " minutos");
        }
        BigDecimal precio = servicio.precioBase() == null ? BigDecimal.ZERO : servicio.precioBase();
        if (precio.signum() < 0) {
            throw new ReglaNegocioException("El precio no puede ser negativo");
        }
        String categoria = opcional(servicio.categoria());
        return repos.servicios().guardar(new Servicio(
                servicio.id(),
                nombre,
                servicio.duracionMinutos(),
                precio,
                categoria == null ? "General" : categoria,
                servicio.activo()));
    }

    // ------------------------------------------------------------- recursos

    public List<Recurso> listarRecursos() {
        return repos.recursos().listar();
    }

    public Recurso guardarRecurso(Recurso recurso) {
        Objects.requireNonNull(recurso, "recurso");
        String nombre = obligatorio(recurso.nombre(), "El nombre del recurso es obligatorio");
        if (recurso.tipo() == null) {
            throw new ReglaNegocioException("Indica el tipo de recurso");
        }
        return repos.recursos().guardar(new Recurso(recurso.id(), nombre, recurso.tipo(), recurso.activo()));
    }

    // ----------------------------------------------------------- configuración

    public String leerConfiguracion(String clave, String porDefecto) {
        return repos.configuracion().leer(clave).orElse(porDefecto);
    }

    public void guardarConfiguracion(String clave, String valor) {
        repos.configuracion().guardar(clave, obligatorio(valor, "El valor no puede estar vacío"));
    }

    // ------------------------------------------------------------ bienvenida y ejemplos

    public boolean bienvenidaCompletada() {
        return repos.configuracion().leer(CLAVE_BIENVENIDA).isPresent();
    }

    public void marcarBienvenidaCompletada() {
        repos.configuracion().guardar(CLAVE_BIENVENIDA, "si");
    }

    /**
     * Guarda todo lo elegido en el asistente en una sola transacción: tipo, etiqueta, horario, ejemplos
     * y la marca de «ya configurado». Si algo falla, no queda nada a medias y el asistente volverá a salir.
     */
    public void completarBienvenida(String tipo, HorarioNegocio horario, boolean cargarEjemplos) {
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(horario, "horario");
        repos.transacciones().ejecutar(() -> {
            guardarConfiguracion(CLAVE_TIPO_NEGOCIO, tipo);
            guardarConfiguracion(CLAVE_ETIQUETA_DATO_EXTRA, ETIQUETA_TIPO.getOrDefault(tipo, "Notas especiales"));
            horario.guardar(repos.configuracion());
            if (cargarEjemplos) {
                sembrarEjemplos(tipo);
            }
            marcarBienvenidaCompletada();
            return null;
        });
    }

    public HorarioNegocio leerHorario() {
        return HorarioNegocio.leer(repos.configuracion());
    }

    public void guardarHorario(HorarioNegocio horario) {
        Objects.requireNonNull(horario, "horario").guardar(repos.configuracion());
    }

    /**
     * Carga servicios y recursos de ejemplo para el tipo de negocio indicado.
     * Solo actúa si el catálogo está vacío, así que nunca duplica ni pisa datos reales.
     *
     * @return {@code true} si se cargaron ejemplos
     */
    public boolean sembrarEjemplos(String tipo) {
        return repos.transacciones().ejecutar(() -> {
            if (!repos.servicios().listar().isEmpty() || !repos.recursos().listar().isEmpty()) {
                return false;
            }
            for (Servicio s : ejemplosServicios(tipo)) {
                repos.servicios().guardar(s);
            }
            for (Recurso r : ejemplosRecursos(tipo)) {
                repos.recursos().guardar(r);
            }
            return true;
        });
    }

    private static List<Servicio> ejemplosServicios(String tipo) {
        return switch (tipo) {
            case "PELUQUERIA" -> List.of(
                    servicio("Corte", 30, "15.00", "Cabello"),
                    servicio("Color", 90, "55.00", "Cabello"),
                    servicio("Peinado", 30, "18.00", "Cabello"),
                    servicio("Arreglo de barba", 15, "8.00", "Barbería"));
            case "CLINICA" -> List.of(
                    servicio("Consulta general", 30, "40.00", "Medicina"),
                    servicio("Revisión", 20, "25.00", "Medicina"),
                    servicio("Fisioterapia", 60, "50.00", "Terapias"));
            case "TALLER" -> List.of(
                    servicio("Revisión oficial", 60, "45.00", "Mantenimiento"),
                    servicio("Cambio de aceite", 30, "35.00", "Mantenimiento"),
                    servicio("Diagnóstico", 45, "30.00", "Diagnóstico"));
            default -> List.of(servicio("Cita general", 30, "20.00", "General"));
        };
    }

    private static List<Recurso> ejemplosRecursos(String tipo) {
        return switch (tipo) {
            case "PELUQUERIA" -> List.of(
                    new Recurso(null, "Lucía", TipoRecurso.PROFESIONAL, true),
                    new Recurso(null, "Marcos", TipoRecurso.PROFESIONAL, true),
                    new Recurso(null, "Sillón 1", TipoRecurso.SILLON, true));
            case "CLINICA" -> List.of(
                    new Recurso(null, "Dra. Ruiz", TipoRecurso.PROFESIONAL, true),
                    new Recurso(null, "Consulta 1", TipoRecurso.BOX, true),
                    new Recurso(null, "Consulta 2", TipoRecurso.BOX, true));
            case "TALLER" -> List.of(
                    new Recurso(null, "Mecánico 1", TipoRecurso.PROFESIONAL, true),
                    new Recurso(null, "Elevador 1", TipoRecurso.BOX, true));
            default -> List.of(new Recurso(null, "Profesional 1", TipoRecurso.PROFESIONAL, true));
        };
    }

    private static Servicio servicio(String nombre, int minutos, String precio, String categoria) {
        return new Servicio(null, nombre, minutos, new BigDecimal(precio), categoria, true);
    }

    // ----------------------------------------------------------------- utilidades

    private static String obligatorio(String texto, String mensajeError) {
        String limpio = opcional(texto);
        if (limpio == null) {
            throw new ReglaNegocioException(mensajeError);
        }
        return limpio;
    }

    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
