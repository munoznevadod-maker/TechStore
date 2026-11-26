package com.techstore.dao;

import com.techstore.model.Producto;

import java.math.BigDecimal;
import java.util.List;

public interface ProductoDao extends CrudDao<Producto> {
    List<Producto> filtrar(String texto, Long categoriaId, BigDecimal precioMinimo, BigDecimal precioMaximo,
                           Integer stockMinimo);
}