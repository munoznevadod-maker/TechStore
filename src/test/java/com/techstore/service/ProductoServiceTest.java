package com.techstore.service;

import com.techstore.config.JsonConfig;
import com.techstore.dao.CategoriaDao;
import com.techstore.dao.ProductoDao;
import com.techstore.dao.ProveedorDao;
import com.techstore.dto.ProductoRequest;
import com.techstore.dto.ProductoResponse;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Producto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductoServiceTest {
    private ProductoDao productoDao;
    private CategoriaDao categoriaDao;
    private ProveedorDao proveedorDao;
    private ProductoService service;

    @BeforeEach
    void setUp() {
        productoDao = mock(ProductoDao.class);
        categoriaDao = mock(CategoriaDao.class);
        proveedorDao = mock(ProveedorDao.class);
        service = new ProductoService(productoDao, categoriaDao, proveedorDao);
    }

    @Test
    void crearProductoValidoDevuelveDatosYProveedores() {
        ProductoRequest request = new ProductoRequest(" PC-100 ", " Equipo de prueba ", "Descripción",
                new BigDecimal("20.50"), 4, 2L, List.of(3L, 5L));
        Producto guardado = new Producto(10, "PC-100", "Equipo de prueba", "Descripción",
                new BigDecimal("20.50"), 4, 2, List.of(3L, 5L), LocalDateTime.now());
        when(categoriaDao.existe(2)).thenReturn(true);
        when(proveedorDao.existe(3)).thenReturn(true);
        when(proveedorDao.existe(5)).thenReturn(true);
        when(productoDao.insertar(any(Producto.class))).thenReturn(guardado);

        ProductoResponse response = service.crear(request);

        assertEquals(10, response.id());
        assertEquals("PC-100", response.codigo());
        assertEquals(List.of(3L, 5L), response.proveedorIds());
    }

    @Test
    void crearProductoConStockNegativoSeRechazaAntesDePersistir() {
        ProductoRequest request = new ProductoRequest("PC-100", "Equipo", null,
                new BigDecimal("20.50"), -1, 2L, List.of());

        assertThrows(ValidationException.class, () -> service.crear(request));

        verify(productoDao, never()).insertar(any(Producto.class));
    }

    @Test
    void crearProductoSinStockSeRechazaAntesDePersistir() throws Exception {
        ProductoRequest request = JsonConfig.MAPPER.readValue("""
                {"codigo":"PC-100","nombre":"Equipo","precio":20.50,"categoriaId":2}
                """, ProductoRequest.class);
        when(categoriaDao.existe(2)).thenReturn(true);
        when(productoDao.insertar(any(Producto.class))).thenReturn(new Producto(10, "PC-100", "Equipo", null,
                new BigDecimal("20.50"), 0, 2, List.of(), LocalDateTime.now()));

        assertThrows(ValidationException.class, () -> service.crear(request));

        verify(productoDao, never()).insertar(any(Producto.class));
    }

    @Test
    void crearProductoConCategoriaInexistenteSeRechaza() {
        ProductoRequest request = new ProductoRequest("PC-100", "Equipo", null,
                new BigDecimal("20.50"), 1, 99L, List.of());
        when(categoriaDao.existe(99)).thenReturn(false);

        assertThrows(ValidationException.class, () -> service.crear(request));

        verify(productoDao, never()).insertar(any(Producto.class));
    }

    @Test
    void obtenerProductoInexistenteLanzaNotFound() {
        when(productoDao.buscarPorId(404)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.obtener(404));
    }

    @Test
    void filtrarProductosCombinaCriterios() {
        Producto producto = new Producto(10, "GPU-100", "Tarjeta gráfica", null,
                new BigDecimal("250.00"), 4, 2, List.of(3L), LocalDateTime.now());
        when(productoDao.filtrar("gráfica", 2L, new BigDecimal("100"), new BigDecimal("500"), 2))
                .thenReturn(List.of(producto));

        List<ProductoResponse> resultados = service.filtrar(" gráfica ", 2L,
                new BigDecimal("100"), new BigDecimal("500"), 2);

        assertEquals(1, resultados.size());
        assertEquals("GPU-100", resultados.getFirst().codigo());
    }

    @Test
    void filtrarProductosConRangoInvertidoSeRechaza() {
        assertThrows(ValidationException.class, () -> service.filtrar(null, null,
                new BigDecimal("500"), new BigDecimal("100"), null));

        verify(productoDao, never()).filtrar(any(), any(), any(), any(), any());
    }

    @Test
    void listarProductosMapeaLasRelaciones() {
        Producto producto = new Producto(10, "GPU-100", "Tarjeta", null, new BigDecimal("250.00"), 4, 2,
                List.of(3L), LocalDateTime.now());
        when(productoDao.listar()).thenReturn(List.of(producto));

        List<ProductoResponse> resultados = service.listar();

        assertEquals(1, resultados.size());
        assertEquals(List.of(3L), resultados.getFirst().proveedorIds());
    }

    @Test
    void actualizarProductoValidoDevuelveLaVersionPersistida() {
        ProductoRequest request = new ProductoRequest("PC-101", " Equipo actualizado ", null,
                new BigDecimal("30.00"), 7, 2L, List.of(3L));
        Producto actualizado = new Producto(10, "PC-101", "Equipo actualizado", null,
                new BigDecimal("30.00"), 7, 2, List.of(3L), LocalDateTime.now());
        when(categoriaDao.existe(2)).thenReturn(true);
        when(proveedorDao.existe(3)).thenReturn(true);
        when(productoDao.actualizar(eq(10L), any(Producto.class))).thenReturn(true);
        when(productoDao.buscarPorId(10)).thenReturn(Optional.of(actualizado));

        ProductoResponse response = service.actualizar(10, request);

        assertEquals("Equipo actualizado", response.nombre());
        assertEquals(7, response.stock());
        assertEquals(List.of(3L), response.proveedorIds());
    }

    @Test
    void actualizarProductoInexistenteLanzaNotFound() {
        when(categoriaDao.existe(2)).thenReturn(true);
        when(productoDao.actualizar(eq(404L), any(Producto.class))).thenReturn(false);

        assertThrows(NotFoundException.class, () -> service.actualizar(404, request(List.of())));

        verify(productoDao, never()).buscarPorId(404);
    }

    @Test
    void eliminarProductoExistenteYNotificaCuandoNoExiste() {
        when(productoDao.eliminar(10)).thenReturn(true);
        when(productoDao.eliminar(404)).thenReturn(false);

        service.eliminar(10);

        assertThrows(NotFoundException.class, () -> service.eliminar(404));
        verify(productoDao, times(2)).eliminar(anyLong());
    }

    @Test
    void rechazaCamposObligatoriosYPreciosInvalidosAntesDePersistir() {
        List<ProductoRequest> invalidos = List.of(
                new ProductoRequest(" ", "Equipo", null, BigDecimal.ONE, 0, 2L, List.of()),
                new ProductoRequest("PC-100", " ", null, BigDecimal.ONE, 0, 2L, List.of()),
                new ProductoRequest("PC-100", "Equipo", null, null, 0, 2L, List.of()),
                new ProductoRequest("PC-100", "Equipo", null, new BigDecimal("-0.01"), 0, 2L, List.of()),
                new ProductoRequest("PC-100", "Equipo", null, new BigDecimal("1.001"), 0, 2L, List.of()));

        invalidos.forEach(request -> assertThrows(ValidationException.class, () -> service.crear(request)));

        verify(productoDao, never()).insertar(any(Producto.class));
    }

    @Test
    void rechazaProveedorInexistenteEIdentificadoresDuplicados() {
        when(categoriaDao.existe(2)).thenReturn(true);
        when(proveedorDao.existe(99)).thenReturn(false);

        assertThrows(ValidationException.class,
                () -> service.crear(new ProductoRequest("PC-100", "Equipo", null,
                        BigDecimal.ONE, 1, 2L, List.of(99L))));
        assertThrows(ValidationException.class,
                () -> service.crear(new ProductoRequest("PC-100", "Equipo", null,
                        BigDecimal.ONE, 1, 2L, List.of(3L, 3L))));

        verify(productoDao, never()).insertar(any(Producto.class));
    }

    @Test
    void propagaConflictosDePersistenciaSinOcultarlos() {
        when(categoriaDao.existe(2)).thenReturn(true);
        RuntimeException conflict = new RuntimeException("código duplicado");
        when(productoDao.insertar(any(Producto.class))).thenThrow(conflict);

        assertSame(conflict, assertThrows(RuntimeException.class, () -> service.crear(request(List.of()))));
    }

    private ProductoRequest request(List<Long> proveedorIds) {
        return new ProductoRequest("PC-100", "Equipo", null, new BigDecimal("20.50"), 4, 2L, proveedorIds);
    }
}