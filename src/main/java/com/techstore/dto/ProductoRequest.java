package com.techstore.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductoRequest(String codigo, String nombre, String descripcion, BigDecimal precio,
                              Integer stock, Long categoriaId, List<Long> proveedorIds) {
}