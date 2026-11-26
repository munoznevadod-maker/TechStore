package com.techstore.service;

import com.techstore.dao.CategoriaDao;
import com.techstore.dto.CategoriaRequest;
import com.techstore.dto.CategoriaResponse;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Categoria;

import java.util.List;

public class CategoriaService implements CrudService<CategoriaRequest, CategoriaResponse> {
    private final CategoriaDao categoriaDao;

    public CategoriaService(CategoriaDao categoriaDao) {
        this.categoriaDao = categoriaDao;
    }

    @Override
    public List<CategoriaResponse> listar() {
        return categoriaDao.listar().stream().map(CategoriaService::respuesta).toList();
    }

    @Override
    public CategoriaResponse obtener(long id) {
        return categoriaDao.buscarPorId(id).map(CategoriaService::respuesta)
                .orElseThrow(() -> new NotFoundException("No existe la categoría con id " + id));
    }

    @Override
    public CategoriaResponse crear(CategoriaRequest request) {
        validar(request);
        return respuesta(categoriaDao.insertar(convertir(request)));
    }

    @Override
    public CategoriaResponse actualizar(long id, CategoriaRequest request) {
        validar(request);
        if (!categoriaDao.actualizar(id, convertir(request))) {
            throw new NotFoundException("No existe la categoría con id " + id);
        }
        return obtener(id);
    }

    @Override
    public void eliminar(long id) {
        if (!categoriaDao.eliminar(id)) {
            throw new NotFoundException("No existe la categoría con id " + id);
        }
    }

    private void validar(CategoriaRequest request) {
        if (request == null || request.nombre() == null || request.nombre().isBlank()) {
            throw new ValidationException("El nombre de la categoría es obligatorio");
        }
        if (request.nombre().trim().length() > 100
                || request.descripcion() != null && request.descripcion().length() > 500) {
            throw new ValidationException("El nombre o la descripción de la categoría supera su longitud máxima");
        }
    }

    private Categoria convertir(CategoriaRequest request) {
        return new Categoria(0, request.nombre().trim(), normalizar(request.descripcion()));
    }

    private static CategoriaResponse respuesta(Categoria categoria) {
        return new CategoriaResponse(categoria.id(), categoria.nombre(), categoria.descripcion());
    }

    private String normalizar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}