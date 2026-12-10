package com.citavex.repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Transacciones explícitas sobre JDBC.
 * <p>
 * {@link #ejecutar(Supplier)} abre una conexión con auto-commit desactivado y la deja
 * asociada al hilo; los repositorios que se llamen dentro reutilizan esa conexión.
 * Si el trabajo lanza una excepción, se hace rollback. Las llamadas anidadas se unen a
 * la transacción externa.
 */
public final class GestorTransacciones {

    private final DataSource dataSource;
    private final ThreadLocal<Connection> enCurso = new ThreadLocal<>();

    public GestorTransacciones(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    public <T> T ejecutar(Supplier<T> trabajo) {
        if (enCurso.get() != null) {
            return trabajo.get();
        }
        Connection con = null;
        try {
            con = dataSource.getConnection();
            con.setAutoCommit(false);
            enCurso.set(con);
            try {
                T resultado = trabajo.get();
                con.commit();
                return resultado;
            } catch (RuntimeException e) {
                deshacerSilenciosamente(con);
                throw e;
            }
        } catch (SQLException e) {
            throw new RepositorioException("Error en la transacción", e);
        } finally {
            enCurso.remove();
            cerrarSilenciosamente(con);
        }
    }

    /** Conexión para una operación de repositorio: propia si no hay transacción activa. */
    Conexion conexion() {
        try {
            Connection actual = enCurso.get();
            if (actual != null) {
                return new Conexion(actual, false);
            }
            return new Conexion(dataSource.getConnection(), true);
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo obtener una conexión", e);
        }
    }

    private static void deshacerSilenciosamente(Connection con) {
        try {
            con.rollback();
        } catch (SQLException ignorada) {
            // La excepción original es la que interesa; la conexión se cierra después.
        }
    }

    private static void cerrarSilenciosamente(Connection con) {
        if (con == null) {
            return;
        }
        try {
            con.close();
        } catch (SQLException ignorada) {
            // Nada útil que hacer: la conexión vuelve al pool o se descarta.
        }
    }

    /** Conexión prestada. Solo cierra la que creó; la de una transacción la cierra su dueño. */
    record Conexion(Connection con, boolean propia) implements AutoCloseable {
        @Override
        public void close() throws SQLException {
            if (propia) {
                con.close();
            }
        }
    }
}
