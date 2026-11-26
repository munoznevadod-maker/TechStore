package com.techstore.dao.jdbc;

import com.techstore.dao.CategoriaDao;
import com.techstore.exception.DataAccessException;
import com.techstore.model.Categoria;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcCategoriaDao implements CategoriaDao {
    private final DataSource dataSource;

    public JdbcCategoriaDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Categoria> listar() {
        List<Categoria> categorias = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT id, nombre, descripcion "
                     + "FROM categorias ORDER BY nombre");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categorias.add(mapear(resultSet));
            }
            return categorias;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudieron consultar las categorías", exception);
        }
    }

    @Override
    public Optional<Categoria> buscarPorId(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id, nombre, descripcion FROM categorias WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapear(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo consultar la categoría", exception);
        }
    }

    @Override
    public Categoria insertar(Categoria categoria) {
        String sql = "INSERT INTO categorias (nombre, descripcion) VALUES (?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignar(statement, categoria);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("La inserción no devolvió el identificador de categoría");
                }
                return new Categoria(keys.getLong(1), categoria.nombre(), categoria.descripcion());
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo insertar la categoría", exception);
        }
    }

    @Override
    public boolean actualizar(long id, Categoria categoria) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE categorias SET nombre = ?, descripcion = ? WHERE id = ?")) {
            asignar(statement, categoria);
            statement.setLong(3, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo actualizar la categoría", exception);
        }
    }

    @Override
    public boolean eliminar(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM categorias WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo eliminar la categoría", exception);
        }
    }

    @Override
    public boolean existe(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM categorias WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo comprobar la categoría", exception);
        }
    }

    private Categoria mapear(ResultSet resultSet) throws SQLException {
        return new Categoria(resultSet.getLong("id"), resultSet.getString("nombre"),
                resultSet.getString("descripcion"));
    }

    private void asignar(PreparedStatement statement, Categoria categoria) throws SQLException {
        statement.setString(1, categoria.nombre());
        statement.setString(2, categoria.descripcion());
    }
}