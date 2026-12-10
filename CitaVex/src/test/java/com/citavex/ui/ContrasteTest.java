package com.citavex.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Auditoría de contraste (WCAG 2.2, nivel AA): el texto normal necesita al menos 4,5:1.
 * Los pares son los que realmente usa {@code citavex.css}. Si se cambia un color, esta prueba avisa.
 */
class ContrasteTest {

    private static final double MINIMO_AA = 4.5;

    private record Par(String uso, String texto, String fondo) {
    }

    private static final List<Par> PARES = List.of(
            new Par("Texto principal", "#0f172a", "#f5f7fb"),
            new Par("Texto de ayuda", "#475569", "#ffffff"),
            new Par("Texto de ayuda sobre fondo de app", "#475569", "#f5f7fb"),
            new Par("Botón primario", "#ffffff", "#4f46e5"),
            new Par("Chip seleccionado", "#312e81", "#e0e7ff"),
            new Par("Cliente elegido", "#3730a3", "#ffffff"),
            new Par("Leyenda programada", "#1d4ed8", "#ffffff"),
            new Par("Leyenda confirmada", "#047857", "#ffffff"),
            new Par("Leyenda completada", "#475569", "#ffffff"),
            new Par("Leyenda cancelada", "#be123c", "#ffffff"),
            new Par("Botón peligro", "#be123c", "#fff1f2"),
            new Par("Título de bloque", "#0f172a", "#eff6ff"),
            new Par("Detalle de bloque", "#334155", "#eff6ff"),
            new Par("Bloque confirmada", "#334155", "#ecfdf5"),
            new Par("Menú: opciones", "#e2e8f0", "#0f172a"),
            new Par("Menú: pie", "#94a3b8", "#0f172a"),
            new Par("Aviso vacío", "#78350f", "#fef3c7"),
            new Par("Aviso de éxito", "#ffffff", "#047857"),
            new Par("Cabecera de tabla", "#334155", "#f8fafc"),
            new Par("Texto de ayuda en campos (placeholder)", "#64748b", "#ffffff"));

    @Test
    @DisplayName("Todos los pares de color de la interfaz cumplen el mínimo AA de 4,5:1")
    void coloresLegibles() {
        for (Par par : PARES) {
            double ratio = contraste(par.texto(), par.fondo());
            assertTrue(ratio >= MINIMO_AA,
                    String.format("%s: %.2f:1 (%s sobre %s) no llega a %.1f:1",
                            par.uso(), ratio, par.texto(), par.fondo(), MINIMO_AA));
        }
    }

    /** Ratio de contraste WCAG entre dos colores #rrggbb. */
    static double contraste(String a, String b) {
        double la = luminancia(a);
        double lb = luminancia(b);
        double claro = Math.max(la, lb);
        double oscuro = Math.min(la, lb);
        return (claro + 0.05) / (oscuro + 0.05);
    }

    private static double luminancia(String hex) {
        int valor = Integer.parseInt(hex.substring(1), 16);
        double r = canal((valor >> 16) & 0xff);
        double g = canal((valor >> 8) & 0xff);
        double b = canal(valor & 0xff);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double canal(int c8) {
        double c = c8 / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
