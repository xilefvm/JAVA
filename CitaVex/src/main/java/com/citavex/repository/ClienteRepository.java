package com.citavex.repository;

import com.citavex.model.Cliente;

import java.util.List;
import java.util.Optional;

public interface ClienteRepository {

    /** Inserta si {@code id} es nulo; si no, actualiza. Devuelve el cliente con su id. */
    Cliente guardar(Cliente cliente);

    Optional<Cliente> buscarPorId(long id);

    /** Busca por nombre o teléfono (contiene, sin distinguir mayúsculas). Texto vacío = todos. */
    List<Cliente> buscar(String texto, int limite);
}
