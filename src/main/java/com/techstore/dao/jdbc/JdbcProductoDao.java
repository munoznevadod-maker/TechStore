package com.techstore.dao.jdbc;

import com.techstore.dao.ProductoDao;
import com.techstore.exception.DataAccessException;
import com.techstore.model.Producto;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcProductoDao implements ProductoDao {
    private static final String SELECT_PRODUCTS = """
            SELECT p.id, p.codigo, p.nombre, p.descripcion, p.precio, p.stock, p.categoria_id,
                   p.fecha_creacion, pp.proveedor_id
            FROM productos p
            LEFT JOIN producto_proveedor pp ON pp.producto_id = p.id
            """;

    private final DataSource dataSource;

    public JdbcProductoDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Producto> listar() {
        return consultar(SELECT_PRODUCTS + " ORDER BY p.id", statement -> {
        });
    }

    @Override
    public Optional<Producto> buscarPorId(long id) {
        List<Producto> productos = consultar(SELECT_PRODUCTS + " WHERE p.id = ? ORDER BY p.id",
                statement -> statement.setLong(1, id));
        return productos.stream().findFirst();
    }

    @Override
    public List<Producto> filtrar(String texto, Long categoriaId, BigDecimal precioMinimo, BigDecimal precioMaximo,
                                  Integer stockMinimo) {
        StringBuilder sql = new StringBuilder(SELECT_PRODUCTS);
        List<Object> parametros = new ArrayList<>();
        if (texto != null) {
            sql.append(" WHERE (p.codigo LIKE ? OR p.nombre LIKE ? OR p.descripcion LIKE ?)");
            String patron = "%" + texto + "%";
            parametros.add(patron);
            parametros.add(patron);
            parametros.add(patron);
        }
        if (categoriaId != null) {
            agregarCondicion(sql, parametros, "p.categoria_id = ?", categoriaId);
        }
        if (precioMinimo != null) {
            agregarCondicion(sql, parametros, "p.precio >= ?", precioMinimo);
        }
        if (precioMaximo != null) {
            agregarCondicion(sql, parametros, "p.precio <= ?", precioMaximo);
        }
        if (stockMinimo != null) {
            agregarCondicion(sql, parametros, "p.stock >= ?", stockMinimo);
        }
        sql.append(" ORDER BY p.id");
        return consultar(sql.toString(), statement -> {
            for (int index = 0; index < parametros.size(); index++) {
                statement.setObject(index + 1, parametros.get(index));
            }
        });
    }

    @Override
    public Producto insertar(Producto producto) {
        String sql = "INSERT INTO productos (codigo, nombre, descripcion, precio, stock, categoria_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long id;
                try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    asignarDatos(statement, producto);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("La inserción no devolvió el identificador del producto");
                        }
                        id = keys.getLong(1);
                    }
                }
                insertarProveedores(connection, id, producto.proveedorIds());
                connection.commit();
                return buscarPorId(id).orElseThrow(() -> new SQLException("No se pudo recuperar el producto insertado"));
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo insertar el producto", exception);
        }
    }

    @Override
    public boolean actualizar(long id, Producto producto) {
        String sql = "UPDATE productos SET codigo = ?, nombre = ?, descripcion = ?, precio = ?, stock = ?, "
                + "categoria_id = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int filas;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    asignarDatos(statement, producto);
                    statement.setLong(7, id);
                    filas = statement.executeUpdate();
                }
                if (filas == 0) {
                    connection.rollback();
                    return false;
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM producto_proveedor WHERE producto_id = ?")) {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                }
                insertarProveedores(connection, id, producto.proveedorIds());
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo actualizar el producto", exception);
        }
    }

    @Override
    public boolean eliminar(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM productos WHERE id = ?")) {
            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo eliminar el producto", exception);
        }
    }

    private List<Producto> consultar(String sql, SqlBinder binder) {
        Map<Long, ProductoBuilder> productos = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    long productId = resultSet.getLong("id");
                    ProductoBuilder producto = productos.computeIfAbsent(productId,
                            ignored -> crearBuilder(resultSet));
                    long proveedorId = resultSet.getLong("proveedor_id");
                    if (!resultSet.wasNull()) {
                        producto.proveedorIds.add(proveedorId);
                    }
                }
            }
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudieron consultar los productos", exception);
        }
        return productos.values().stream().map(ProductoBuilder::build).toList();
    }

    private void agregarCondicion(StringBuilder sql, List<Object> parametros, String condicion, Object valor) {
        sql.append(sql.indexOf(" WHERE ") >= 0 ? " AND " : " WHERE ").append(condicion);
        parametros.add(valor);
    }

    private ProductoBuilder crearBuilder(ResultSet resultSet) {
        try {
            return new ProductoBuilder(resultSet.getLong("id"), resultSet.getString("codigo"),
                    resultSet.getString("nombre"), resultSet.getString("descripcion"),
                    resultSet.getBigDecimal("precio"), resultSet.getInt("stock"),
                    resultSet.getLong("categoria_id"), resultSet.getTimestamp("fecha_creacion").toLocalDateTime());
        } catch (SQLException exception) {
            throw new DataAccessException("No se pudo leer un producto", exception);
        }
    }

    private void asignarDatos(PreparedStatement statement, Producto producto) throws SQLException {
        statement.setString(1, producto.codigo());
        statement.setString(2, producto.nombre());
        statement.setString(3, producto.descripcion());
        statement.setBigDecimal(4, producto.precio());
        statement.setInt(5, producto.stock());
        statement.setLong(6, producto.categoriaId());
    }

    private void insertarProveedores(Connection connection, long productoId, List<Long> proveedorIds)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO producto_proveedor (producto_id, proveedor_id) VALUES (?, ?)")) {
            for (Long proveedorId : proveedorIds) {
                statement.setLong(1, productoId);
                statement.setLong(2, proveedorId);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private void rollback(Connection connection, Exception originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }

    @FunctionalInterface
    private interface SqlBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }

    private static final class ProductoBuilder {
        private final long id;
        private final String codigo;
        private final String nombre;
        private final String descripcion;
        private final java.math.BigDecimal precio;
        private final int stock;
        private final long categoriaId;
        private final java.time.LocalDateTime fechaCreacion;
        private final List<Long> proveedorIds = new ArrayList<>();

        private ProductoBuilder(long id, String codigo, String nombre, String descripcion,
                                java.math.BigDecimal precio, int stock, long categoriaId,
                                java.time.LocalDateTime fechaCreacion) {
            this.id = id;
            this.codigo = codigo;
            this.nombre = nombre;
            this.descripcion = descripcion;
            this.precio = precio;
            this.stock = stock;
            this.categoriaId = categoriaId;
            this.fechaCreacion = fechaCreacion;
        }

        private Producto build() {
            return new Producto(id, codigo, nombre, descripcion, precio, stock, categoriaId, proveedorIds,
                    fechaCreacion);
        }
    }
}