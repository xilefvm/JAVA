package com.citavex.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Crea el {@link DataSource} (HikariCP + SQLite) y aplica las migraciones al arrancar.
 * <p>
 * Para migrar a PostgreSQL basta con cambiar la URL y el dialecto del esquema;
 * los repositorios usan JDBC estándar con {@code PreparedStatement}.
 */
public final class DatabaseConfig {

    // Cada posición corresponde a una versión consecutiva, empezando en 1.
    private static final List<String> MIGRACIONES = List.of("/db/schema.sql");
    private static final String PROPIEDAD_RUTA = "citavex.db";

    private DatabaseConfig() {
    }

    /**
     * Ruta del fichero SQLite. Se puede sobrescribir con {@code -Dcitavex.db=ruta}.
     * Por defecto: {@code ~/.citavex/citavex.db}.
     */
    public static Path rutaPorDefecto() {
        String override = System.getProperty(PROPIEDAD_RUTA);
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        return Path.of(System.getProperty("user.home"), ".citavex", "citavex.db");
    }

    /**
     * Abre el pool sobre el fichero indicado y aplica el esquema.
     * Si el esquema falla, el pool se cierra antes de propagar la excepción.
     */
    public static HikariDataSource crearDataSource(Path archivo) {
        Objects.requireNonNull(archivo, "archivo");
        Path absoluto = archivo.toAbsolutePath();
        try {
            Path carpeta = absoluto.getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo crear el directorio de la base de datos", e);
        }

        HikariConfig config = new HikariConfig();
        // foreign_keys: enforcement por conexión. busy_timeout: espera ante escrituras concurrentes.
        config.setJdbcUrl("jdbc:sqlite:" + absoluto + "?foreign_keys=true&busy_timeout=5000");
        config.setPoolName("citavex-sqlite");
        // SQLite serializa las escrituras: un pool pequeño evita contención inútil.
        config.setMaximumPoolSize(4);
        config.setAutoCommit(true);

        HikariDataSource dataSource = new HikariDataSource(config);
        try {
            inicializarEsquema(dataSource);
        } catch (SQLException | RuntimeException e) {
            dataSource.close();
            throw new IllegalStateException("No se pudo inicializar el esquema de Citavex", e);
        }
        return dataSource;
    }

    /** Aplica las versiones pendientes y guarda la versión en la misma transacción. */
    static void inicializarEsquema(DataSource dataSource) throws SQLException {
        try (Connection con = dataSource.getConnection(); Statement st = con.createStatement()) {
            st.execute("PRAGMA journal_mode = WAL");
            st.execute("BEGIN IMMEDIATE");
            try {
                int version;
                try (ResultSet resultado = st.executeQuery("PRAGMA user_version")) {
                    if (!resultado.next()) {
                        throw new SQLException("No se pudo leer la versión de SQLite");
                    }
                    version = resultado.getInt(1);
                }
                if (version < 0 || version > MIGRACIONES.size()) {
                    throw new SQLException("Versión de esquema no compatible: " + version);
                }
                for (int indice = version; indice < MIGRACIONES.size(); indice++) {
                    for (String sql : dividirSentencias(leerEsquema(MIGRACIONES.get(indice)))) {
                        st.execute(sql);
                    }
                    st.execute("PRAGMA user_version = " + (indice + 1));
                }
                st.execute("COMMIT");
            } catch (SQLException | RuntimeException error) {
                try {
                    st.execute("ROLLBACK");
                } catch (SQLException falloRollback) {
                    error.addSuppressed(falloRollback);
                }
                throw error;
            }
        }
    }

    /**
     * Separa el script en sentencias. Ignora comentarios {@code --} y líneas vacías.
     * Un {@code CREATE TRIGGER} termina en la línea {@code END;} (su cuerpo contiene ';').
     */
    static List<String> dividirSentencias(String script) {
        List<String> resultado = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        boolean enTrigger = false;

        for (String linea : script.split("\\R")) {
            String recortada = linea.strip();
            if (recortada.isEmpty() || recortada.startsWith("--")) {
                continue;
            }
            if (actual.isEmpty() && recortada.toUpperCase().startsWith("CREATE TRIGGER")) {
                enTrigger = true;
            }
            actual.append(linea).append('\n');

            boolean finSentencia = enTrigger
                    ? recortada.equalsIgnoreCase("END;")
                    : recortada.endsWith(";");
            if (finSentencia) {
                String sql = actual.toString().strip();
                resultado.add(sql.substring(0, sql.length() - 1));
                actual.setLength(0);
                enTrigger = false;
            }
        }
        return resultado;
    }

    private static String leerEsquema(String ruta) {
        try (InputStream in = DatabaseConfig.class.getResourceAsStream(ruta)) {
            if (in == null) {
                throw new IllegalStateException("No se encuentra el recurso " + ruta);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + ruta, e);
        }
    }
}
