package com.citavex.repository;

import javax.sql.DataSource;

/**
 * Agrupa los repositorios JDBC y el gestor de transacciones compartido.
 * Para migrar a otro motor se sustituye solo la fábrica {@link #crear(DataSource)}.
 */
public record Repositorios(
        ClienteRepository clientes,
        ServicioRepository servicios,
        RecursoRepository recursos,
        CitaRepository citas,
        ConfiguracionRepository configuracion,
        GestorTransacciones transacciones) {

    public static Repositorios crear(DataSource dataSource) {
        GestorTransacciones gestor = new GestorTransacciones(dataSource);
        return new Repositorios(
                new JdbcClienteRepository(gestor),
                new JdbcServicioRepository(gestor),
                new JdbcRecursoRepository(gestor),
                new JdbcCitaRepository(gestor),
                new JdbcConfiguracionRepository(gestor),
                gestor);
    }
}
