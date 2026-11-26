package com.techstore.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductoResponse(long id, String codigo, String nombre, String descripcion, BigDecimal precio,
                               int stock, long categoriaId, List<Long> proveedorIds, LocalDateTime fechaCreacion) {
}