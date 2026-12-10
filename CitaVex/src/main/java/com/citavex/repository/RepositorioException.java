package com.citavex.repository;

/** Error de acceso a datos. Envuelve las {@code SQLException} para que la capa de servicio no dependa de JDBC. */
public class RepositorioException extends RuntimeException {

    public RepositorioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
