package com.citavex.repository;

import com.citavex.model.Recurso;
import com.citavex.model.TipoRecurso;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class JdbcRecursoRepository implements RecursoRepository {

    private static final String SELECT = "SELECT id, nombre, tipo, activo FROM recursos";

    private final GestorTransacciones gestor;

    JdbcRecursoRepository(GestorTransacciones gestor) {
        this.gestor = gestor;
    }

    @Override
    public Recurso guardar(Recurso r) {
        return r.id() == null ? insertar(r) : actualizar(r);
    }

    private Recurso insertar(Recurso r) {
        String sql = "INSERT INTO recursos (nombre, tipo, activo) VALUES (?, ?, ?)";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            vincular(ps, r);
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                claves.next();
                return new Recurso(claves.getLong(1), r.nombre(), r.tipo(), r.activo());
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo guardar el recurso", e);
        }
    }

    private Recurso actualizar(Recurso r) {
        String sql = "UPDATE recursos SET nombre = ?, tipo = ?, activo = ? WHERE id = ?";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            vincular(ps, r);
            ps.setLong(4, r.id());
            if (ps.executeUpdate() == 0) {
                throw new RepositorioException("Recurso no encontrado: " + r.id(), null);
            }
            return r;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo actualizar el recurso", e);
        }
    }

    @Override
    public Optional<Recurso> buscarPorId(long id) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo leer el recurso " + id, e);
        }
    }

    @Override
    public List<Recurso> listar() {
        return consultar(SELECT + " ORDER BY tipo, nombre COLLATE NOCASE");
    }

    @Override
    public List<Recurso> listarActivos() {
        return consultar(SELECT + " WHERE activo = 1 ORDER BY tipo, nombre COLLATE NOCASE");
    }

    private List<Recurso> consultar(String sql) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Recurso> resultado = new ArrayList<>();
            while (rs.next()) {
                resultado.add(mapear(rs));
            }
            return resultado;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudieron listar los recursos", e);
        }
    }

    private static void vincular(PreparedStatement ps, Recurso r) throws SQLException {
        ps.setString(1, r.nombre());
        ps.setString(2, r.tipo().name());
        ps.setInt(3, r.activo() ? 1 : 0);
    }

    private static Recurso mapear(ResultSet rs) throws SQLException {
        return new Recurso(
                rs.getLong("id"),
                rs.getString("nombre"),
                TipoRecurso.valueOf(rs.getString("tipo")),
                rs.getInt("activo") == 1);
    }
}
