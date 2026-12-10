package com.citavex.service;

import com.citavex.config.DatabaseConfig;
import com.citavex.config.UbicacionBase;

import javax.crypto.Cipher;
import javax.crypto.AEADBadTagException;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Arrays;

/** Exporta una instantánea consistente y la protege con una contraseña. */
public final class CopiasSeguridad {
    private static final byte[] FORMATO = {'C', 'I', 'T', 'A', 'V', 'E', 'X', 1};
    private static final int SAL_BYTES = 16;
    private static final int NONCE_BYTES = 12;
    private static final SecureRandom AZAR = new SecureRandom();

    private final DataSource datos;
    private final Path carpetaBase;
    private final UbicacionBase ubicacion;

    public CopiasSeguridad(DataSource datos, Path base) {
        this.datos = datos;
        this.carpetaBase = base.toAbsolutePath().normalize().getParent();
        this.ubicacion = new UbicacionBase(base);
    }

    public void recuperarParaReinicio(Path copia, char[] clave)
            throws IOException, GeneralSecurityException, SQLException {
        Path recuperada = ubicacion.nuevaRecuperacion();
        recuperar(copia, recuperada, clave);
        boolean activada = false;
        try {
            try (var base = DatabaseConfig.crearDataSource(recuperada);
                 var con = base.getConnection();
                 var consulta = con.createStatement();
                 var resultado = consulta.executeQuery("PRAGMA quick_check")) {
                if (!resultado.next() || !"ok".equals(resultado.getString(1))) {
                    throw new ReglaNegocioException("La base recuperada no supera la comprobación de integridad.");
                }
            }
            ubicacion.activarAlReiniciar(recuperada);
            activada = true;
        } finally {
            if (!activada) {
                Files.deleteIfExists(recuperada);
            }
        }
    }

    public void crear(Path destino, char[] clave) throws IOException, SQLException, GeneralSecurityException {
        if (clave.length < 12) {
            throw new ReglaNegocioException("Usa una contraseña de al menos 12 caracteres.");
        }
        destino = nuevoArchivo(destino);
        Path carpetaTemporal = Files.createTempDirectory(carpetaBase, "copia-");
        Path instantanea = carpetaTemporal.resolve("instantanea.db");
        try {
            // SQLite incorpora las transacciones confirmadas del WAL en un único archivo.
            try (var con = datos.getConnection();
                 var consulta = con.prepareStatement("VACUUM INTO ?")) {
                consulta.setString(1, instantanea.toString());
                consulta.execute();
            }
            byte[] parametros = new byte[SAL_BYTES + NONCE_BYTES];
            AZAR.nextBytes(parametros);
            Path temporal = Files.createTempFile(destino.getParent(), ".citavex-", ".tmp");
            try {
                Cipher cifrado = cifrado(Cipher.ENCRYPT_MODE, clave, parametros);
                try (var entrada = Files.newInputStream(instantanea);
                     var salida = Files.newOutputStream(temporal)) {
                    salida.write(FORMATO);
                    salida.write(parametros);
                    transferir(entrada, salida, cifrado);
                }
                Files.move(temporal, destino);
            } finally {
                Files.deleteIfExists(temporal);
            }
        } finally {
            Files.deleteIfExists(instantanea);
            Files.deleteIfExists(carpetaTemporal);
        }
    }

    /** Recupera en un archivo nuevo. La aplicación puede seguir usando su base actual. */
    public void recuperar(Path copia, Path destino, char[] clave) throws IOException, GeneralSecurityException {
        destino = nuevoArchivo(destino);
        Path temporal = Files.createTempFile(destino.getParent(), ".citavex-", ".tmp");
        try {
            try (var entrada = Files.newInputStream(copia)) {
                byte[] formato = entrada.readNBytes(FORMATO.length);
                byte[] parametros = entrada.readNBytes(SAL_BYTES + NONCE_BYTES);
                if (!Arrays.equals(formato, FORMATO) || parametros.length != SAL_BYTES + NONCE_BYTES) {
                    throw new ReglaNegocioException("El archivo no tiene un formato de copia compatible.");
                }
                Cipher descifrado = cifrado(Cipher.DECRYPT_MODE, clave, parametros);
                try (var salida = Files.newOutputStream(temporal)) {
                    transferir(entrada, salida, descifrado);
                } catch (AEADBadTagException error) {
                    throw new ReglaNegocioException("Contraseña incorrecta o copia dañada.");
                }
            }
            Files.move(temporal, destino);
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private static Path nuevoArchivo(Path destino) {
        Path ruta = destino.toAbsolutePath().normalize();
        if (Files.exists(ruta, LinkOption.NOFOLLOW_LINKS)) {
            throw new ReglaNegocioException("Elige un nombre de archivo que todavía no exista.");
        }
        return ruta;
    }

    private static void transferir(InputStream entrada, OutputStream salida, Cipher cifrado)
            throws IOException, GeneralSecurityException {
        byte[] bloque = new byte[8192];
        int leidos;
        try {
            while ((leidos = entrada.read(bloque)) != -1) {
                byte[] resultado = cifrado.update(bloque, 0, leidos);
                if (resultado != null) {
                    salida.write(resultado);
                }
            }
            byte[] finalAutenticado = cifrado.doFinal();
            try {
                salida.write(finalAutenticado);
            } finally {
                Arrays.fill(finalAutenticado, (byte) 0);
            }
        } finally {
            Arrays.fill(bloque, (byte) 0);
        }
    }

    private static Cipher cifrado(int modo, char[] clave, byte[] parametros) throws GeneralSecurityException {
        byte[] sal = Arrays.copyOf(parametros, SAL_BYTES);
        PBEKeySpec especificacion = new PBEKeySpec(clave, sal, 600_000, 256);
        try {
            byte[] derivada = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(especificacion).getEncoded();
            try {
                Cipher cifrado = Cipher.getInstance("AES/GCM/NoPadding");
                cifrado.init(modo, new SecretKeySpec(derivada, "AES"),
                        new GCMParameterSpec(128, parametros, SAL_BYTES, NONCE_BYTES));
                cifrado.updateAAD(FORMATO);
                return cifrado;
            } finally {
                Arrays.fill(derivada, (byte) 0);
            }
        } finally {
            especificacion.clearPassword();
        }
    }
}
