package com.techstore.service;

import com.techstore.dao.ProveedorDao;
import com.techstore.dto.ProveedorRequest;
import com.techstore.dto.ProveedorResponse;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Proveedor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProveedorServiceTest {
    private ProveedorDao proveedorDao;
    private ProveedorService service;

    @BeforeEach
    void setUp() {
        proveedorDao = mock(ProveedorDao.class);
        service = new ProveedorService(proveedorDao);
    }

    @Test
    void listaProveedores() {
        when(proveedorDao.listar()).thenReturn(List.of(
                new Proveedor(1, "Distribuidor", "Ana", "ventas@example.com", "900", "Madrid")));

        List<ProveedorResponse> result = service.listar();

        assertEquals(1, result.size());
        assertEquals("Distribuidor", result.getFirst().nombre());
        assertEquals("ventas@example.com", result.getFirst().email());
    }

    @Test
    void creaProveedorNormalizandoCampos() {
        when(proveedorDao.insertar(any(Proveedor.class))).thenReturn(
                new Proveedor(5, "Proveedor nuevo", "Ana", "ana@example.com", null, null));

        ProveedorResponse result = service.crear(new ProveedorRequest(
                " Proveedor nuevo ", " Ana ", " ana@example.com ", " ", null));

        assertEquals(5, result.id());
        assertEquals("Proveedor nuevo", result.nombre());
        assertEquals("ana@example.com", result.email());
        assertNull(result.telefono());
    }

    @Test
    void obtieneProveedorInexistenteComoNotFound() {
        when(proveedorDao.buscarPorId(404)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.obtener(404));
    }

    @Test
    void actualizaProveedorExistente() {
        when(proveedorDao.actualizar(5, new Proveedor(0, "Actualizado", null, null, null, null)))
                .thenReturn(true);
        when(proveedorDao.buscarPorId(5)).thenReturn(Optional.of(
                new Proveedor(5, "Actualizado", null, null, null, null)));

        ProveedorResponse result = service.actualizar(5, new ProveedorRequest("Actualizado", null,
                null, null, null));

        assertEquals("Actualizado", result.nombre());
    }

    @Test
    void actualizarYEliminarProveedorInexistenteLanzaNotFound() {
        when(proveedorDao.actualizar(404, new Proveedor(0, "Nuevo", null, null, null, null)))
                .thenReturn(false);
        when(proveedorDao.eliminar(404)).thenReturn(false);

        assertThrows(NotFoundException.class,
                () -> service.actualizar(404, new ProveedorRequest("Nuevo", null, null, null, null)));
        assertThrows(NotFoundException.class, () -> service.eliminar(404));
    }

    @Test
    void eliminaProveedorExistente() {
        when(proveedorDao.eliminar(5)).thenReturn(true);

        service.eliminar(5);

        verify(proveedorDao).eliminar(5);
    }

    @Test
    void rechazaNombreCorreoYLongitudesInvalidas() {
        assertThrows(ValidationException.class, () -> service.crear(null));
        assertThrows(ValidationException.class,
                () -> service.crear(new ProveedorRequest("  ", null, null, null, null)));
        assertThrows(ValidationException.class,
                () -> service.crear(new ProveedorRequest("Proveedor", null, "correo-inválido", null, null)));
        assertThrows(ValidationException.class,
                () -> service.crear(new ProveedorRequest("x".repeat(121), null, null, null, null)));
        assertThrows(ValidationException.class,
                () -> service.crear(new ProveedorRequest("Proveedor", null, null, "x".repeat(31), null)));

        verify(proveedorDao, never()).insertar(any(Proveedor.class));
    }

    @Test
    void propagaErroresDeDuplicidadDeLaBaseDeDatos() {
        DataAccessException duplicate = new DataAccessException("No se pudo insertar el proveedor",
                new SQLException("Duplicate entry", "23000", 1062));
        when(proveedorDao.insertar(any(Proveedor.class))).thenThrow(duplicate);

        assertSame(duplicate, assertThrows(DataAccessException.class,
                () -> service.crear(new ProveedorRequest("Proveedor", null, null, null, null))));
    }
}