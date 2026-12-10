package com.citavex.repository;

import com.citavex.model.Cita;
import com.citavex.model.EstadoCita;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

final class JdbcCitaRepository implements CitaRepository {

    /** Estados que bloquean el recurso. Se derivan del enum para no duplicar la regla en Java. */
    private static final List<EstadoCita> ESTADOS_OCUPAN_AGENDA = Arrays.stream(EstadoCita.values())
            .filter(EstadoCita::ocupaAgenda)
            .toList();

    private static final String SELECT_CITA =
            "SELECT id, cliente_id, servicio_id, recurso_id, inicio, fin, estado, notas FROM citas";

    private final GestorTransacciones gestor;

    JdbcCitaRepository(GestorTransacciones gestor) {
        this.gestor = gestor;
    }

    @Override
    public Cita insertar(Cita cita) {
        String sql = "INSERT INTO citas (cliente_id, servicio_id, recurso_id, inicio, fin, estado, notas) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            vincular(ps, cita);
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                claves.next();
                return cita.conId(claves.getLong(1));
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo insertar la cita", e);
        }
    }

    @Override
    public void actualizar(Cita cita) {
        String sql = "UPDATE citas SET cliente_id = ?, servicio_id = ?, recurso_id = ?, inicio = ?, fin = ?, "
                + "estado = ?, notas = ? WHERE id = ?";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            vincular(ps, cita);
            ps.setLong(8, cita.id());
            if (ps.executeUpdate() == 0) {
                throw new RepositorioException("Cita no encontrada: " + cita.id(), null);
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo actualizar la cita", e);
        }
    }

    @Override
    public Optional<Cita> buscarPorId(long id) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(SELECT_CITA + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapearCita(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo leer la cita " + id, e);
        }
    }

    @Override
    public List<CitaDetalle> buscar(FiltroCitas filtro) {
        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.cliente_id, c.servicio_id, c.recurso_id, c.inicio, c.fin, c.estado, c.notas, "
                        + "cl.nombre AS cliente_nombre, s.nombre AS servicio_nombre, r.nombre AS recurso_nombre "
                        + "FROM citas c "
                        + "JOIN clientes cl ON cl.id = c.cliente_id "
                        + "JOIN servicios s ON s.id = c.servicio_id "
                        + "JOIN recursos r ON r.id = c.recurso_id "
                        + "WHERE 1 = 1");
        List<Object> parametros = new ArrayList<>();

        if (filtro.inicioDesde() != null) {
            sql.append(" AND c.inicio >= ?");
            parametros.add(FechaSql.aTexto(filtro.inicioDesde()));
        }
        if (filtro.inicioHastaExclusivo() != null) {
            sql.append(" AND c.inicio < ?");
            parametros.add(FechaSql.aTexto(filtro.inicioHastaExclusivo()));
        }
        if (filtro.estado() != null) {
            sql.append(" AND c.estado = ?");
            parametros.add(filtro.estado().name());
        }
        if (filtro.recursoId() != null) {
            sql.append(" AND c.recurso_id = ?");
            parametros.add(filtro.recursoId());
        }
        if (filtro.clienteId() != null) {
            sql.append(" AND c.cliente_id = ?");
            parametros.add(filtro.clienteId());
        }
        sql.append(" ORDER BY c.inicio, c.id");

        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql.toString())) {
            for (int i = 0; i < parametros.size(); i++) {
                ps.setObject(i + 1, parametros.get(i));
            }
            List<CitaDetalle> resultado = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(new CitaDetalle(
                            mapearCita(rs),
                            rs.getString("cliente_nombre"),
                            rs.getString("servicio_nombre"),
                            rs.getString("recurso_nombre")));
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudieron buscar las citas", e);
        }
    }

    @Override
    public List<Cita> solapadas(long recursoId, LocalDateTime inicio, LocalDateTime fin, Long excluirId) {
        String marcas = String.join(",", Collections.nCopies(ESTADOS_OCUPAN_AGENDA.size(), "?"));
        String sql = SELECT_CITA + " WHERE recurso_id = ? AND inicio < ? AND fin > ? AND id <> ?"
                + " AND estado IN (" + marcas + ") ORDER BY inicio";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            ps.setLong(1, recursoId);
            ps.setString(2, FechaSql.aTexto(fin));
            ps.setString(3, FechaSql.aTexto(inicio));
            ps.setLong(4, excluirId == null ? -1L : excluirId);
            int indice = 5;
            for (EstadoCita estado : ESTADOS_OCUPAN_AGENDA) {
                ps.setString(indice++, estado.name());
            }
            List<Cita> resultado = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultado.add(mapearCita(rs));
                }
            }
            return resultado;
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo comprobar solapes", e);
        }
    }

    private static void vincular(PreparedStatement ps, Cita c) throws SQLException {
        ps.setLong(1, c.clienteId());
        ps.setLong(2, c.servicioId());
        ps.setLong(3, c.recursoId());
        ps.setString(4, FechaSql.aTexto(c.inicio()));
        ps.setString(5, FechaSql.aTexto(c.fin()));
        ps.setString(6, c.estado().name());
        ps.setString(7, c.notas());
    }

    private static Cita mapearCita(ResultSet rs) throws SQLException {
        return new Cita(
                rs.getLong("id"),
                rs.getLong("cliente_id"),
                rs.getLong("servicio_id"),
                rs.getLong("recurso_id"),
                FechaSql.desdeTexto(rs.getString("inicio")),
                FechaSql.desdeTexto(rs.getString("fin")),
                EstadoCita.valueOf(rs.getString("estado")),
                rs.getString("notas"));
    }
}
