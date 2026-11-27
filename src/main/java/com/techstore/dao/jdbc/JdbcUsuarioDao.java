package com.techstore.dao.jdbc;

import com.techstore.dao.UsuarioDao;
import com.techstore.exception.DataAccessException;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

public class JdbcUsuarioDao implements UsuarioDao {
    private static final String COLUMNAS = "id_usuario, nombre, apellidos, username, email, password_hash, rol, fecha_registro";
    private final DataSource dataSource;

    public JdbcUsuarioDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        String sql = "SELECT " + COLUMNAS + " FROM usuarios WHERE email = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapear(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo consultar la cuenta de usuario", exception);
        }
    }

    @Override
    public boolean existePorEmailOUsername(String email, String username) {
        String sql = "SELECT 1 FROM usuarios WHERE email = ? OR username = ? LIMIT 1";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            statement.setString(2, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo comprobar la cuenta de usuario", exception);
        }
    }

    @Override
    public Usuario insertar(Usuario usuario) {
        String sql = "INSERT INTO usuarios (nombre, apellidos, username, email, password_hash, rol) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, usuario.nombre());
            statement.setString(2, usuario.apellidos());
            statement.setString(3, usuario.username());
            statement.setString(4, usuario.email());
            statement.setString(5, usuario.passwordHash());
            statement.setString(6, usuario.rol().name());
            statement.executeUpdate();
            long id;
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("La inserción no devolvió el identificador de usuario");
                }
                id = keys.getLong(1);
            }
            try (PreparedStatement query = connection.prepareStatement(
                    "SELECT " + COLUMNAS + " FROM usuarios WHERE id_usuario = ?")) {
                query.setLong(1, id);
                try (ResultSet resultSet = query.executeQuery()) {
                    if (!resultSet.next()) {
                        throw new SQLException("No se pudo recuperar el usuario creado");
                    }
                    return mapear(resultSet);
                }
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo crear la cuenta de usuario", exception);
        }
    }

    private Usuario mapear(ResultSet resultSet) throws SQLException {
        Timestamp fecha = resultSet.getTimestamp("fecha_registro");
        return new Usuario(resultSet.getLong("id_usuario"), resultSet.getString("nombre"),
                resultSet.getString("apellidos"), resultSet.getString("username"), resultSet.getString("email"),
                resultSet.getString("password_hash"), RolUsuario.valueOf(resultSet.getString("rol")),
                fecha == null ? null : fecha.toLocalDateTime());
    }
}