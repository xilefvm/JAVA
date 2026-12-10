package com.citavex.repository;

import com.citavex.model.Cliente;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class JdbcClienteRepository implements ClienteRepository {

    private static final String SELECT =
            "SELECT id, nombre, telefono, email, notas, dato_extra FROM clientes";

    private final GestorTransacciones gestor;

    JdbcClienteRepository(GestorTransacciones gestor) {
        this.gestor = gestor;
    }

    @Override
    public Cliente guardar(Cliente cliente) {
        return cliente.id() == null ? insertar(cliente) : actualizar(cliente);
    }

    private Cliente insertar(Cliente cliente) {
        String sql = "INSERT INTO clientes (nombre, telefono, email, notas, dato_extra) VALUES (?, ?, ?, ?, ?)";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            vincular(ps, cliente);
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                claves.next();
                return cliente.conId(claves.getLong(1));
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo guardar el cliente", e);
        }
    }

    private Cliente actualizar(Cliente cliente) {
        String sql = "UPDATE clientes SET nombre = ?, telefono = ?, email = ?, notas = ?, dato_extra = ? WHERE id = ?";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            vincular(ps, cliente);
            ps.setLong(6, cliente.id());
            if (ps.executeUpdate() == 0) {
                throw new RepositorioException("Cliente no encontrado: " + cliente.id(), null);
            }
            return cliente;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo actualizar el cliente", e);
        }
    }

    @Override
    public Optional<Cliente> buscarPorId(long id) {
        String sql = SELECT + " WHERE id = ?";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo leer el cliente " + id, e);
        }
    }

    @Override
    public List<Cliente> buscar(String texto, int limite) {
        String sql = SELECT + " WHERE nombre LIKE ? OR telefono LIKE ? ORDER BY nombre COLLATE NOCASE LIMIT ?";
        String patron = "%" + (texto == null ? "" : texto.strip()) + "%";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            ps.setString(1, patron);
            ps.setString(2, patron);
            ps.setInt(3, limite);
            List<Cliente> resultado = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapear(rs));
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo buscar clientes", e);
        }
    }

    private static void vincular(PreparedStatement ps, Cliente c) throws SQLException {
        ps.setString(1, c.nombre());
        ps.setString(2, c.telefono());
        ps.setString(3, c.email());
        ps.setString(4, c.notas());
        ps.setString(5, c.datoExtra());
    }

    private static Cliente mapear(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getLong("id"),
                rs.getString("nombre"),
                rs.getString("telefono"),
                rs.getString("email"),
                rs.getString("notas"),
                rs.getString("dato_extra"));
    }
}
