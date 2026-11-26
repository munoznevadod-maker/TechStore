package com.techstore.dao.jdbc;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.techstore.dao.CategoriaDao;
import com.techstore.dao.ProductoDao;
import com.techstore.dao.ProveedorDao;
import com.techstore.exception.DataAccessException;
import com.techstore.model.Categoria;
import com.techstore.model.Producto;
import com.techstore.model.Proveedor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class JdbcDaoIntegrationTest {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("techstore_test")
            .withUsername("techstore_test")
            .withPassword("techstore_test")
            .withInitScript("db/init.sql");

    private static HikariDataSource dataSource;
    private static CategoriaDao categoriaDao;
    private static ProveedorDao proveedorDao;
    private static ProductoDao productoDao;
    private long categoriaId;
    private long proveedorId;
    private long segundoProveedorId;

    @BeforeAll
    static void crearDaos() {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(MYSQL.getJdbcUrl());
        config.setUsername(MYSQL.getUsername());
        config.setPassword(MYSQL.getPassword());
        config.setMaximumPoolSize(4);
        dataSource = new HikariDataSource(config);
        categoriaDao = new JdbcCategoriaDao(dataSource);
        proveedorDao = new JdbcProveedorDao(dataSource);
        productoDao = new JdbcProductoDao(dataSource);
        assertEquals("Portátiles", categoriaDao.buscarPorId(2).orElseThrow().nombre());
        assertEquals("Ana Pérez", proveedorDao.buscarPorId(1).orElseThrow().contacto());
    }

    @AfterAll
    static void cerrarDataSource() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @BeforeEach
    void prepararRegistrosAislados() throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM producto_proveedor");
            statement.executeUpdate("DELETE FROM productos");
            statement.executeUpdate("DELETE FROM proveedores");
            statement.executeUpdate("DELETE FROM categorias");
        }
        categoriaId = categoriaDao.insertar(new Categoria(0, "Categoría base", "Fixture de integración")).id();
        proveedorId = insertarProveedor("Proveedor base").id();
        segundoProveedorId = insertarProveedor("Segundo proveedor").id();
    }

    @Test
    void categoriaDaoCubreCrudExistenciaYRegistrosInexistentes() {
        Categoria created = categoriaDao.insertar(new Categoria(0, "Componentes", "Piezas"));

        assertTrue(created.id() > 0);
        assertTrue(categoriaDao.listar().contains(created));
        assertEquals(Optional.of(created), categoriaDao.buscarPorId(created.id()));
        assertTrue(categoriaDao.existe(created.id()));
        assertTrue(categoriaDao.actualizar(created.id(), new Categoria(0, "Hardware", "Piezas")));
        assertEquals("Hardware", categoriaDao.buscarPorId(created.id()).orElseThrow().nombre());
        assertFalse(categoriaDao.actualizar(999_999, new Categoria(0, "Ausente", null)));
        assertTrue(categoriaDao.eliminar(created.id()));
        assertFalse(categoriaDao.eliminar(created.id()));
        assertFalse(categoriaDao.existe(999_999));
    }

    @Test
    void proveedorDaoCubreCrudExistenciaYRegistrosInexistentes() {
        Proveedor created = insertarProveedor("Proveedor temporal");

        assertTrue(created.id() > 0);
        assertTrue(proveedorDao.listar().contains(created));
        assertEquals(Optional.of(created), proveedorDao.buscarPorId(created.id()));
        assertTrue(proveedorDao.existe(created.id()));
        Proveedor updated = new Proveedor(0, "Proveedor actualizado", "Contacto", "actualizado@example.com",
                "900", "Sevilla");
        assertTrue(proveedorDao.actualizar(created.id(), updated));
        assertEquals("actualizado@example.com", proveedorDao.buscarPorId(created.id()).orElseThrow().email());
        assertFalse(proveedorDao.actualizar(999_999, updated));
        assertTrue(proveedorDao.eliminar(created.id()));
        assertFalse(proveedorDao.eliminar(created.id()));
        assertFalse(proveedorDao.existe(999_999));
    }

    @Test
    void daosRechazanRegistrosDuplicadosConErrorDeIntegridad() {
        categoriaDao.insertar(new Categoria(0, "Única", null));
        proveedorDao.insertar(new Proveedor(0, "Único", null, null, null, null));

        DataAccessException duplicateCategory = assertThrows(DataAccessException.class,
                () -> categoriaDao.insertar(new Categoria(0, "Única", null)));
        DataAccessException duplicateSupplier = assertThrows(DataAccessException.class,
                () -> proveedorDao.insertar(new Proveedor(0, "Único", null, null, null, null)));

        assertTrue(duplicateCategory.esViolacionIntegridad());
        assertTrue(duplicateSupplier.esViolacionIntegridad());
    }

    @Test
    void productoDaoCubreCrudRelacionesYFiltros() {
        Producto created = productoDao.insertar(producto("IT-001", "Equipo de prueba", categoriaId,
                List.of(proveedorId)));

        assertTrue(created.id() > 0);
        assertEquals(List.of(proveedorId), created.proveedorIds());
        assertEquals(Optional.of(created), productoDao.buscarPorId(created.id()));
        assertTrue(productoDao.listar().contains(created));
        assertEquals(1, productoDao.filtrar("Equipo", categoriaId, new BigDecimal("20.00"),
                new BigDecimal("30.00"), 4).size());
        Producto changed = new Producto(created.id(), "IT-001", "Equipo actualizado", null,
                new BigDecimal("30.00"), 8, categoriaId, List.of(segundoProveedorId), LocalDateTime.now());

        assertTrue(productoDao.actualizar(created.id(), changed));
        Producto loaded = productoDao.buscarPorId(created.id()).orElseThrow();
        assertEquals("Equipo actualizado", loaded.nombre());
        assertEquals(8, loaded.stock());
        assertEquals(List.of(segundoProveedorId), loaded.proveedorIds());
        assertFalse(productoDao.actualizar(999_999, changed));
        assertTrue(productoDao.eliminar(created.id()));
        assertFalse(productoDao.eliminar(created.id()));
        assertTrue(productoDao.buscarPorId(created.id()).isEmpty());
    }

    @Test
    void productoDaoRechazaCodigoDuplicadoYCategoriaInexistente() {
        productoDao.insertar(producto("DUP-001", "Primero", categoriaId, List.of()));

        assertTrue(assertThrows(DataAccessException.class,
                () -> productoDao.insertar(producto("DUP-001", "Duplicado", categoriaId, List.of())))
                .esViolacionIntegridad());
        assertTrue(assertThrows(DataAccessException.class,
                () -> productoDao.insertar(producto("FK-001", "Sin categoría", 999_999, List.of())))
                .esViolacionIntegridad());
        assertEquals(1, contar("productos"));
    }

    @Test
    void relacionDeProveedorInvalidaRevierteLaInsercionDelProducto() {
        Producto invalid = producto("TX-001", "Debe revertirse", categoriaId, List.of(999_999L));

        assertTrue(assertThrows(DataAccessException.class, () -> productoDao.insertar(invalid))
                .esViolacionIntegridad());

        assertEquals(0, contar("productos"));
    }

    @Test
    void relacionInvalidaRevierteTodaLaActualizacionYConservaAsociaciones() {
        Producto original = productoDao.insertar(producto("TX-002", "Original", categoriaId,
                List.of(proveedorId)));
        Producto invalidUpdate = new Producto(original.id(), "TX-002-NEW", "No debe guardarse", null,
                new BigDecimal("99.00"), 99, categoriaId, List.of(999_999L), LocalDateTime.now());

        assertTrue(assertThrows(DataAccessException.class,
                () -> productoDao.actualizar(original.id(), invalidUpdate)).esViolacionIntegridad());

        Producto unchanged = productoDao.buscarPorId(original.id()).orElseThrow();
        assertEquals("Original", unchanged.nombre());
        assertEquals(4, unchanged.stock());
        assertEquals(List.of(proveedorId), unchanged.proveedorIds());
    }

    @Test
    void restriccionesDePrecioStockYClavesForaneasSonAplicadasPorMysql() {
        Producto negativePrice = new Producto(0, "NEG-PRICE", "Precio inválido", null,
                new BigDecimal("-1.00"), 1, categoriaId, List.of(), LocalDateTime.now());
        Producto negativeStock = new Producto(0, "NEG-STOCK", "Stock inválido", null,
                BigDecimal.ONE, -1, categoriaId, List.of(), LocalDateTime.now());

        DataAccessException priceViolation = assertThrows(DataAccessException.class,
                () -> productoDao.insertar(negativePrice));
        assertTrue(priceViolation.esViolacionIntegridad(), describeSqlError(priceViolation));
        assertTrue(assertThrows(DataAccessException.class, () -> productoDao.insertar(negativeStock))
                .esViolacionIntegridad());
        assertEquals(0, contar("productos"));
    }

    @Test
    void categoriaReferenciadaNoSeEliminaYProveedorEliminadoLiberaLaRelacion() {
        Producto linked = productoDao.insertar(producto("REL-001", "Relacionado", categoriaId,
                List.of(proveedorId)));

        assertTrue(assertThrows(DataAccessException.class, () -> categoriaDao.eliminar(categoriaId))
                .esViolacionIntegridad());
        assertTrue(proveedorDao.eliminar(proveedorId));
        assertEquals(List.of(), productoDao.buscarPorId(linked.id()).orElseThrow().proveedorIds());
        assertTrue(categoriaDao.existe(categoriaId));
    }

    private Proveedor insertarProveedor(String nombre) {
        return proveedorDao.insertar(new Proveedor(0, nombre, "Contacto", nombre.replace(' ', '.')
                .toLowerCase() + "@example.com", "900", "Madrid"));
    }

    private Producto producto(String codigo, String nombre, long categoria, List<Long> proveedorIds) {
        return new Producto(0, codigo, nombre, "Producto de integración", new BigDecimal("25.00"), 4,
                categoria, proveedorIds, LocalDateTime.now());
    }

    private int contar(String table) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM " + table);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getInt(1);
        } catch (SQLException exception) {
            throw new AssertionError("No se pudo contar la tabla " + table, exception);
        }
    }

    private String describeSqlError(DataAccessException exception) {
        for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                return "SQLState=" + sqlException.getSQLState() + ", código=" + sqlException.getErrorCode()
                        + ": " + sqlException.getMessage();
            }
        }
        return exception.getMessage();
    }
}