package com.citavex.repository;

import java.util.Optional;

/** Pares clave-valor de la tabla {@code configuracion} (tipo de negocio, etiqueta del dato extra…). */
public interface ConfiguracionRepository {

    Optional<String> leer(String clave);

    void guardar(String clave, String valor);
}
