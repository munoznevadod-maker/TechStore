package com.techstore.service;

import com.techstore.dao.CategoriaDao;
import com.techstore.dto.CategoriaRequest;
import com.techstore.dto.CategoriaResponse;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Categoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CategoriaServiceTest {
    private CategoriaDao categoriaDao;
    private CategoriaService service;

    @BeforeEach
    void setUp() {
        categoriaDao = mock(CategoriaDao.class);
        service = new CategoriaService(categoriaDao);
    }

    @Test
    void listaCategorias() {
        when(categoriaDao.listar()).thenReturn(List.of(new Categoria(1, "Componentes", "Hardware")));

        List<CategoriaResponse> result = service.listar();

        assertEquals(1, result.size());
        assertEquals("Componentes", result.getFirst().nombre());
    }

    @Test
    void creaCategoriaNormalizandoEspacios() {
        when(categoriaDao.insertar(any(Categoria.class)))
                .thenReturn(new Categoria(5, "Nueva", "Descripción"));

        CategoriaResponse result = service.crear(new CategoriaRequest(" Nueva ", " Descripción "));

        assertEquals(5, result.id());
        assertEquals("Nueva", result.nombre());
        assertEquals("Descripción", result.descripcion());
    }

    @Test
    void obtieneCategoriaInexistenteComoNotFound() {
        when(categoriaDao.buscarPorId(404)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.obtener(404));
    }

    @Test
    void actualizaCategoriaExistente() {
        when(categoriaDao.actualizar(5, new Categoria(0, "Actualizada", null))).thenReturn(true);
        when(categoriaDao.buscarPorId(5)).thenReturn(Optional.of(new Categoria(5, "Actualizada", null)));

        CategoriaResponse result = service.actualizar(5, new CategoriaRequest("Actualizada", null));

        assertEquals("Actualizada", result.nombre());
    }

    @Test
    void actualizarYEliminarCategoriaInexistenteLanzaNotFound() {
        when(categoriaDao.actualizar(404, new Categoria(0, "Nueva", null))).thenReturn(false);
        when(categoriaDao.eliminar(404)).thenReturn(false);

        assertThrows(NotFoundException.class,
                () -> service.actualizar(404, new CategoriaRequest("Nueva", null)));
        assertThrows(NotFoundException.class, () -> service.eliminar(404));
    }

    @Test
    void eliminaCategoriaExistente() {
        when(categoriaDao.eliminar(5)).thenReturn(true);

        service.eliminar(5);

        verify(categoriaDao).eliminar(5);
    }

    @Test
    void rechazaNombreObligatorioYCamposDemasiadoLargos() {
        assertThrows(ValidationException.class, () -> service.crear(null));
        assertThrows(ValidationException.class, () -> service.crear(new CategoriaRequest("  ", null)));
        assertThrows(ValidationException.class,
                () -> service.crear(new CategoriaRequest("x".repeat(101), null)));
        assertThrows(ValidationException.class,
                () -> service.crear(new CategoriaRequest("Válida", "x".repeat(501))));

        verify(categoriaDao, never()).insertar(any(Categoria.class));
    }

    @Test
    void propagaErroresDeDuplicidadDeLaBaseDeDatos() {
        DataAccessException duplicate = new DataAccessException("No se pudo insertar la categoría",
                new SQLException("Duplicate entry", "23000", 1062));
        when(categoriaDao.insertar(any(Categoria.class))).thenThrow(duplicate);

        assertSame(duplicate, assertThrows(DataAccessException.class,
                () -> service.crear(new CategoriaRequest("Componentes", null))));
    }
}