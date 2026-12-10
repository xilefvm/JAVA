package com.citavex.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

final class JdbcConfiguracionRepository implements ConfiguracionRepository {

    private final GestorTransacciones gestor;

    JdbcConfiguracionRepository(GestorTransacciones gestor) {
        this.gestor = gestor;
    }

    @Override
    public Optional<String> leer(String clave) {
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement("SELECT valor FROM configuracion WHERE clave = ?")) {
            ps.setString(1, clave);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(rs.getString("valor")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo leer la configuración " + clave, e);
        }
    }

    @Override
    public void guardar(String clave, String valor) {
        String sql = "INSERT INTO configuracion (clave, valor) VALUES (?, ?) "
                + "ON CONFLICT(clave) DO UPDATE SET valor = excluded.valor";
        try (GestorTransacciones.Conexion cx = gestor.conexion();
             PreparedStatement ps = cx.con().prepareStatement(sql)) {
            ps.setString(1, clave);
            ps.setString(2, valor);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RepositorioException("No se pudo guardar la configuración " + clave, e);
        }
    }
}
