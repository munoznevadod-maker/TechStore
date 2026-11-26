package com.techstore.dao;

import java.util.List;
import java.util.Optional;

public interface CrudDao<T> {
    List<T> listar();

    Optional<T> buscarPorId(long id);

    T insertar(T entidad);

    boolean actualizar(long id, T entidad);

    boolean eliminar(long id);
}