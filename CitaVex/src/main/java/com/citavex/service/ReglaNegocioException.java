package com.citavex.service;

/** Incumplimiento de una regla de negocio. El mensaje es apto para mostrarlo al usuario. */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
