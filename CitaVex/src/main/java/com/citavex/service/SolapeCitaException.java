package com.citavex.service;

/** El recurso ya tiene otra cita activa en el intervalo solicitado. */
public class SolapeCitaException extends ReglaNegocioException {

    public SolapeCitaException(String mensaje) {
        super(mensaje);
    }
}
