package com.citavex.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

/** Guarda qué base local se abrirá en el siguiente arranque. */
public final class UbicacionBase {
    private static final Pattern NOMBRE_RECUPERADO =
            Pattern.compile("citavex-recuperada-[0-9a-f-]{36}\\.db");

    private final Path original;
    private final Path selector;

    public UbicacionBase(Path original) {
        this.original = original.toAbsolutePath().normalize();
        selector = this.original.resolveSibling(this.original.getFileName() + ".activa");
    }

    public Path actual() {
        if (Files.notExists(selector)) {
            return original;
        }
        try {
            String nombre = Files.readString(selector).strip();
            if (!NOMBRE_RECUPERADO.matcher(nombre).matches()) {
                throw new IOException("El selector de la base activa no es válido: " + selector);
            }
            Path archivo = selector.resolveSibling(nombre);
            if (!Files.isRegularFile(archivo)) {
                throw new IOException("No se encuentra la base activa: " + archivo);
            }
            return archivo;
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo localizar la base activa de CitaVex", error);
        }
    }

    public Path nuevaRecuperacion() {
        return selector.resolveSibling("citavex-recuperada-" + UUID.randomUUID() + ".db");
    }

    public void activarAlReiniciar(Path archivo) throws IOException {
        Path ruta = archivo.toAbsolutePath().normalize();
        String nombre = ruta.getFileName().toString();
        if (!selector.getParent().equals(ruta.getParent())
                || !NOMBRE_RECUPERADO.matcher(nombre).matches() || !Files.isRegularFile(ruta)) {
            throw new IOException("El archivo recuperado no se puede activar: " + archivo);
        }
        Path temporal = Files.createTempFile(selector.getParent(), ".base-activa-", ".tmp");
        try {
            Files.writeString(temporal, nombre);
            Files.move(temporal, selector, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporal);
        }
    }
}
