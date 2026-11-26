package com.techstore.dao;

import com.techstore.model.Categoria;

public interface CategoriaDao extends CrudDao<Categoria> {
    boolean existe(long id);
}