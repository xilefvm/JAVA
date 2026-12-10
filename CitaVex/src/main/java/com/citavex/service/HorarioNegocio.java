package com.citavex.service;

import com.citavex.repository.ConfiguracionRepository;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Horario semanal del negocio: para cada día, una franja de apertura y cierre, o ningún valor si está cerrado.
 * Limita las horas libres que se ofrecen al agendar.
 */
public final class HorarioNegocio {

    /** Franja de un día: hora de apertura y de cierre. */
    public record Franja(LocalTime apertura, LocalTime cierre) {
        public Franja {
            Objects.requireNonNull(apertura, "apertura");
            Objects.requireNonNull(cierre, "cierre");
            if (!cierre.isAfter(apertura)) {
                throw new IllegalArgumentException("El cierre debe ser posterior a la apertura");
            }
        }
    }

    static final String PREFIJO_CLAVE = "horario_";
    static final String CERRADO = "CERRADO";

    public static final Franja POR_DEFECTO = new Franja(LocalTime.of(9, 0), LocalTime.of(20, 0));

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("HH:mm");

    private final Map<DayOfWeek, Franja> franjas;

    public HorarioNegocio(Map<DayOfWeek, Franja> franjas) {
        this.franjas = new EnumMap<>(Objects.requireNonNull(franjas, "franjas"));
    }

    /** Lunes a sábado de 09:00 a 20:00; domingo cerrado. */
    public static HorarioNegocio porDefecto() {
        Map<DayOfWeek, Franja> mapa = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            if (dia != DayOfWeek.SUNDAY) {
                mapa.put(dia, POR_DEFECTO);
            }
        }
        return new HorarioNegocio(mapa);
    }

    /** La misma franja en los días indicados; el resto cerrados. */
    public static HorarioNegocio uniforme(LocalTime apertura, LocalTime cierre, Set<DayOfWeek> dias) {
        Franja franja = new Franja(apertura, cierre);
        Map<DayOfWeek, Franja> mapa = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dia : dias) {
            mapa.put(dia, franja);
        }
        return new HorarioNegocio(mapa);
    }

    /** Franja de ese día, o vacío si el negocio cierra. */
    public Optional<Franja> de(DayOfWeek dia) {
        return Optional.ofNullable(franjas.get(dia));
    }

    public Map<DayOfWeek, Franja> franjas() {
        return Map.copyOf(franjas);
    }

    /** Lee el horario guardado. Si no hay ningún día configurado, usa el horario por defecto. */
    public static HorarioNegocio leer(ConfiguracionRepository configuracion) {
        Map<DayOfWeek, Franja> mapa = new EnumMap<>(DayOfWeek.class);
        boolean hayAlgunDia = false;
        for (DayOfWeek dia : DayOfWeek.values()) {
            Optional<String> valor = configuracion.leer(clave(dia));
            if (valor.isEmpty()) {
                continue;
            }
            hayAlgunDia = true;
            analizar(valor.get()).ifPresent(franja -> mapa.put(dia, franja));
        }
        return hayAlgunDia ? new HorarioNegocio(mapa) : porDefecto();
    }

    /** Guarda los siete días: la franja o «CERRADO». */
    public void guardar(ConfiguracionRepository configuracion) {
        for (DayOfWeek dia : DayOfWeek.values()) {
            Franja franja = franjas.get(dia);
            String valor = franja == null ? CERRADO
                    : franja.apertura().format(FORMATO) + "-" + franja.cierre().format(FORMATO);
            configuracion.guardar(clave(dia), valor);
        }
    }

    static String clave(DayOfWeek dia) {
        return PREFIJO_CLAVE + dia.name();
    }

    private static Optional<Franja> analizar(String valor) {
        if (CERRADO.equals(valor)) {
            return Optional.empty();
        }
        try {
            String[] partes = valor.split("-");
            return Optional.of(new Franja(
                    LocalTime.parse(partes[0].strip(), FORMATO),
                    LocalTime.parse(partes[1].strip(), FORMATO)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
