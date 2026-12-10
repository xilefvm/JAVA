package com.citavex.model;

/**
 * Cliente del negocio. {@code datoExtra} es el campo configurable
 * (matrícula, mascota, historial…) cuya etiqueta vive en la tabla {@code configuracion}.
 * {@code id} es {@code null} mientras el cliente no esté persistido.
 */
public record Cliente(
        Long id,
        String nombre,
        String telefono,
        String email,
        String notas,
        String datoExtra) {

    public Cliente conId(long nuevoId) {
        return new Cliente(nuevoId, nombre, telefono, email, notas, datoExtra);
    }
}
