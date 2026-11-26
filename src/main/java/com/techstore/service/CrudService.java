package com.techstore.service;

import java.util.List;

public interface CrudService<Q, R> {
    List<R> listar();

    R obtener(long id);

    R crear(Q request);

    R actualizar(long id, Q request);

    void eliminar(long id);
}