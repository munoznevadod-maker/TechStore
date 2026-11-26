package com.techstore.dao.jdbc;

import com.techstore.dao.ProveedorDao;
import com.techstore.exception.DataAccessException;
import com.techstore.model.Proveedor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcProveedorDao implements ProveedorDao {
    private static final String COLUMNS = "id, nombre, contacto, email, telefono, direccion";

    private final DataSource dataSource;

    public JdbcProveedorDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Proveedor> listar() {
        List<Proveedor> proveedores = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + COLUMNS + " FROM proveedores ORDER BY nombre");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                proveedores.add(mapear(resultSet));
            }
            return proveedores;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudieron consultar los proveedores", exception);
        }
    }

    @Override
    public Optional<Proveedor> buscarPorId(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT " + COLUMNS + " FROM proveedores WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapear(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo consultar el proveedor", exception);
        }
    }

    @Override
    public Proveedor insertar(Proveedor proveedor) {
        String sql = "INSERT INTO proveedores (nombre, contacto, email, telefono, direccion) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignar(statement, proveedor);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("La inserción no devolvió el identificador de proveedor");
                }
                return new Proveedor(keys.getLong(1), proveedor.nombre(), proveedor.contacto(), proveedor.email(),
                        proveedor.telefono(), proveedor.direccion());
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo insertar el proveedor", exception);
        }
    }

    @Override
    public boolean actualizar(long id, Proveedor proveedor) {
        String sql = "UPDATE proveedores SET nombre = ?, contacto = ?, email = ?, telefono = ?, direccion = ? "
                + "WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            asignar(statement, proveedor);
            statement.setLong(6, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo actualizar el proveedor", exception);
        }
    }

    @Override
    public boolean eliminar(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM proveedores WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo eliminar el proveedor", exception);
        }
    }

    @Override
    public boolean existe(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM proveedores WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo comprobar el proveedor", exception);
        }
    }

    private Proveedor mapear(ResultSet resultSet) throws SQLException {
        return new Proveedor(resultSet.getLong("id"), resultSet.getString("nombre"),
                resultSet.getString("contacto"), resultSet.getString("email"),
                resultSet.getString("telefono"), resultSet.getString("direccion"));
    }

    private void asignar(PreparedStatement statement, Proveedor proveedor) throws SQLException {
        statement.setString(1, proveedor.nombre());
        statement.setString(2, proveedor.contacto());
        statement.setString(3, proveedor.email());
        statement.setString(4, proveedor.telefono());
        statement.setString(5, proveedor.direccion());
    }
}