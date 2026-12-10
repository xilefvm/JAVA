package com.citavex.config;

import com.citavex.service.CopiasSeguridad;
import com.citavex.service.ReglaNegocioException;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseConfigTest {

    @TempDir
    Path carpeta;

    @Test
    @DisplayName("El divisor separa CREATE TRIGGER completos aunque contengan ';' internos")
    void divisorRespetaTriggers() {
        String script = """
                -- comentario
                CREATE TABLE a (x INTEGER);
                CREATE TRIGGER t BEFORE INSERT ON a
                BEGIN
                    SELECT RAISE(ABORT, 'x');
                END;
                INSERT INTO a VALUES (1);
                """;

        List<String> sentencias = DatabaseConfig.dividirSentencias(script);

        assertEquals(3, sentencias.size());
        assertTrue(sentencias.get(1).startsWith("CREATE TRIGGER"));
        assertTrue(sentencias.get(1).endsWith("END"));
        for (String s : sentencias) {
            assertFalse(s.endsWith(";"), s);
        }
    }

    @Test
    @DisplayName("El esquema real se aplica y es idempotente")
    void esquemaIdempotente() throws SQLException {
        Path archivo = carpeta.resolve("esquema.db");

        try (HikariDataSource primera = DatabaseConfig.crearDataSource(archivo)) {
            primera.close();
        }
        try (HikariDataSource segunda = DatabaseConfig.crearDataSource(archivo);
             var con = segunda.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM sqlite_master WHERE type = 'trigger' AND name LIKE 'trg_citas_%'")) {
            rs.next();
            assertEquals(2, rs.getInt(1));
        }
    }

    @Test
    void adoptaUnaBaseSinVersionYConservaSusDatos() throws SQLException {
        Path archivo = carpeta.resolve("existente.db");
        try (var con = DriverManager.getConnection("jdbc:sqlite:" + archivo);
             var st = con.createStatement()) {
            st.execute("CREATE TABLE configuracion (clave TEXT PRIMARY KEY, valor TEXT NOT NULL)");
            st.execute("INSERT INTO configuracion VALUES ('tipo_negocio', 'TALLER')");
        }
        try (var datos = DatabaseConfig.crearDataSource(archivo);
             var con = datos.getConnection();
             var st = con.createStatement()) {
            try (var resultado = st.executeQuery("PRAGMA user_version")) {
                assertTrue(resultado.next());
                assertEquals(1, resultado.getInt(1));
            }
            try (var resultado = st.executeQuery("SELECT valor FROM configuracion WHERE clave = 'tipo_negocio'")) {
                assertTrue(resultado.next());
                assertEquals("TALLER", resultado.getString(1));
            }
        }
    }

    @Test
    void copiaCifradaIncluyeElWalYRechazaCambiosYContraseñasIncorrectas() throws Exception {
        Path archivo = carpeta.resolve("actual.db");
        Path copia = carpeta.resolve("copia.cvx");
        Path recuperada = carpeta.resolve("recuperada.db");
        Path fallida = carpeta.resolve("fallida.db");
        char[] clave = "una contraseña de prueba".toCharArray();
        try (var datos = DatabaseConfig.crearDataSource(archivo);
             var con = datos.getConnection();
             var st = con.createStatement()) {
            st.execute("INSERT INTO clientes (nombre) VALUES ('Cliente de prueba')");
            var copias = new CopiasSeguridad(datos, archivo);
            copias.crear(copia, clave);
            assertThrows(ReglaNegocioException.class,
                    () -> copias.recuperar(copia, fallida, "contraseña incorrecta".toCharArray()));
            assertFalse(Files.exists(fallida));
            copias.recuperar(copia, recuperada, clave);
            assertThrows(ReglaNegocioException.class, () -> copias.recuperar(copia, recuperada, clave));
            byte[] alterada = Files.readAllBytes(copia);
            alterada[alterada.length - 1] ^= 1;
            Files.write(copia, alterada);
            assertThrows(ReglaNegocioException.class, () -> copias.recuperar(copia, fallida, clave));
            assertFalse(Files.exists(fallida));
        }
        try (var datos = DatabaseConfig.crearDataSource(recuperada);
             var con = datos.getConnection();
             var st = con.createStatement();
             var resultado = st.executeQuery("SELECT nombre FROM clientes")) {
            assertTrue(resultado.next());
            assertEquals("Cliente de prueba", resultado.getString(1));
        }
    }

    @Test
    void recuperacionGuiadaCambiaLaBaseDelSiguienteInicioYConservaLaAnterior() throws Exception {
        Path original = carpeta.resolve("citavex.db");
        Path copia = carpeta.resolve("copia.cvx");
        char[] clave = "una contraseña de prueba".toCharArray();
        UbicacionBase ubicacion = new UbicacionBase(original);
        Path recuperada;
        try (var datos = DatabaseConfig.crearDataSource(original);
             var con = datos.getConnection();
             var st = con.createStatement()) {
            st.execute("INSERT INTO configuracion VALUES ('bienvenida_completada', 'si')");
            st.execute("INSERT INTO clientes (nombre) VALUES ('Cliente anterior a la copia')");
            var copias = new CopiasSeguridad(datos, original);
            copias.crear(copia, clave);
            st.execute("INSERT INTO clientes (nombre) VALUES ('Cliente posterior a la copia')");

            assertThrows(ReglaNegocioException.class,
                    () -> copias.recuperarParaReinicio(copia, "contraseña incorrecta".toCharArray()));
            assertEquals(original, ubicacion.actual());
            copias.recuperarParaReinicio(copia, clave);
            recuperada = ubicacion.actual();
            assertFalse(original.equals(recuperada));
            assertThrows(ReglaNegocioException.class,
                    () -> copias.recuperarParaReinicio(copia, "contraseña incorrecta".toCharArray()));
            assertEquals(recuperada, ubicacion.actual());
            copias.recuperarParaReinicio(copia, clave);
            assertFalse(recuperada.equals(ubicacion.actual()));
            assertTrue(Files.exists(recuperada));
            try (var resultado = st.executeQuery("SELECT COUNT(*) FROM clientes")) {
                assertTrue(resultado.next());
                assertEquals(2, resultado.getInt(1));
            }
        }
        try (var datos = DatabaseConfig.crearDataSource(new UbicacionBase(original).actual());
             var con = datos.getConnection();
             var st = con.createStatement()) {
            try (var resultado = st.executeQuery("SELECT nombre FROM clientes")) {
                assertTrue(resultado.next());
                assertEquals("Cliente anterior a la copia", resultado.getString(1));
                assertFalse(resultado.next());
            }
            try (var resultado = st.executeQuery(
                    "SELECT valor FROM configuracion WHERE clave = 'bienvenida_completada'")) {
                assertTrue(resultado.next());
                assertEquals("si", resultado.getString(1));
            }
        }
    }
}
