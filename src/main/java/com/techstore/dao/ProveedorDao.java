package com.techstore.dao;

import com.techstore.model.Proveedor;

public interface ProveedorDao extends CrudDao<Proveedor> {
    boolean existe(long id);
}