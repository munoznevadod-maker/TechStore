package com.techstore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record Producto(long id, String codigo, String nombre, String descripcion, BigDecimal precio,
                       int stock, long categoriaId, List<Long> proveedorIds, LocalDateTime fechaCreacion) {
    public Producto {
        proveedorIds = List.copyOf(proveedorIds);
    }
}