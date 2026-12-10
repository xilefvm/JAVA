package com.citavex.repository;

import com.citavex.model.Servicio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class JdbcServicioRepository implements ServicioRepository {

    private static final String SELECT =
            "SELECT id, nombre, duracion_min, precio_base, categoria, activo FROM servicios";

    private final GestorTransacciones gestor;

    JdbcServicioRepository(GestorTransacciones gestor) {
        this.gestor = gestor;
    }

    @Override
    public Servicio guardar(Servicio s) {
        return s.id() == null ? insertar(s) : actualizar(s);
    }

    private Servicio insertar(Servicio s) {
        String sql = "INSERT INTO servicios (nombre, duracion_min, precio_base, categoria, activo) VALUES (?, ?, ?, ?, ?)";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            vincular(ps, s);
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                claves.next();
                return new Servicio(claves.getLong(1), s.nombre(), s.duracionMinutos(),
                        s.precioBase(), s.categoria(), s.activo());
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo guardar el servicio", e);
        }
    }

    private Servicio actualizar(Servicio s) {
        String sql = "UPDATE servicios SET nombre = ?, duracion_min = ?, precio_base = ?, categoria = ?, activo = ? WHERE id = ?";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            vincular(ps, s);
            ps.setLong(6, s.id());
            if (ps.executeUpdate() == 0) {
                throw new RepositorioException("Servicio no encontrado: " + s.id(), null);
            }
            return s;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo actualizar el servicio", e);
        }
    }

    @Override
    public Optional<Servicio> buscarPorId(long id) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo leer el servicio " + id, e);
        }
    }

    @Override
    public List<Servicio> listar() {
        return consultar(SELECT + " ORDER BY categoria, nombre COLLATE NOCASE");
    }

    @Override
    public List<Servicio> listarActivos() {
        return consultar(SELECT + " WHERE activo = 1 ORDER BY categoria, nombre COLLATE NOCASE");
    }

    private List<Servicio> consultar(String sql) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Servicio> resultado = new ArrayList<>();
            while (rs.next()) {
                resultado.add(mapear(rs));
            }
            return resultado;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudieron listar los servicios", e);
        }
    }

    private static void vincular(PreparedStatement ps, Servicio s) throws SQLException {
        ps.setString(1, s.nombre());
        ps.setInt(2, s.duracionMinutos());
        ps.setBigDecimal(3, s.precioBase());
        ps.setString(4, s.categoria());
        ps.setInt(5, s.activo() ? 1 : 0);
    }

    private static Servicio mapear(ResultSet rs) throws SQLException {
        BigDecimal precio = rs.getBigDecimal("precio_base").setScale(2, RoundingMode.HALF_UP);
        return new Servicio(
                rs.getLong("id"),
                rs.getString("nombre"),
                rs.getInt("duracion_min"),
                precio,
                rs.getString("categoria"),
                rs.getInt("activo") == 1);
    }
}
