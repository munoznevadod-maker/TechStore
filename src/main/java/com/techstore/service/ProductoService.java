package com.techstore.service;

import com.techstore.dao.CategoriaDao;
import com.techstore.dao.ProductoDao;
import com.techstore.dao.ProveedorDao;
import com.techstore.dto.ProductoRequest;
import com.techstore.dto.ProductoResponse;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Producto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;

public class ProductoService implements CrudService<ProductoRequest, ProductoResponse> {
    private final ProductoDao productoDao;
    private final CategoriaDao categoriaDao;
    private final ProveedorDao proveedorDao;

    public ProductoService(ProductoDao productoDao, CategoriaDao categoriaDao, ProveedorDao proveedorDao) {
        this.productoDao = productoDao;
        this.categoriaDao = categoriaDao;
        this.proveedorDao = proveedorDao;
    }

    @Override
    public List<ProductoResponse> listar() {
        return productoDao.listar().stream().map(ProductoService::respuesta).toList();
    }

    public List<ProductoResponse> filtrar(String texto, Long categoriaId, BigDecimal precioMinimo,
                                          BigDecimal precioMaximo, Integer stockMinimo) {
        if (texto != null && texto.length() > 100) {
            throw new ValidationException("El texto de búsqueda no puede superar 100 caracteres");
        }
        if (categoriaId != null && categoriaId <= 0) {
            throw new ValidationException("La categoría debe tener un identificador válido");
        }
        if (precioMinimo != null && precioMinimo.compareTo(BigDecimal.ZERO) < 0
                || precioMaximo != null && precioMaximo.compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Los precios de búsqueda no pueden ser negativos");
        }
        if (precioMinimo != null && precioMaximo != null && precioMinimo.compareTo(precioMaximo) > 0) {
            throw new ValidationException("El precio mínimo no puede superar el precio máximo");
        }
        if (stockMinimo != null && stockMinimo < 0) {
            throw new ValidationException("El stock mínimo no puede ser negativo");
        }
        String textoNormalizado = texto == null || texto.isBlank() ? null : texto.trim();
        return productoDao.filtrar(textoNormalizado, categoriaId, precioMinimo, precioMaximo, stockMinimo)
                .stream().map(ProductoService::respuesta).toList();
    }

    @Override
    public ProductoResponse obtener(long id) {
        return productoDao.buscarPorId(id).map(ProductoService::respuesta)
                .orElseThrow(() -> new NotFoundException("No existe el producto con id " + id));
    }

    @Override
    public ProductoResponse crear(ProductoRequest request) {
        validar(request);
        Producto producto = convertir(0, request);
        return respuesta(productoDao.insertar(producto));
    }

    @Override
    public ProductoResponse actualizar(long id, ProductoRequest request) {
        validar(request);
        Producto producto = convertir(id, request);
        if (!productoDao.actualizar(id, producto)) {
            throw new NotFoundException("No existe el producto con id " + id);
        }
        return obtener(id);
    }

    @Override
    public void eliminar(long id) {
        if (!productoDao.eliminar(id)) {
            throw new NotFoundException("No existe el producto con id " + id);
        }
    }

    private void validar(ProductoRequest request) {
        if (request == null) {
            throw new ValidationException("El cuerpo de la solicitud es obligatorio");
        }
        validarTexto(request.codigo(), "El código", 40);
        validarTexto(request.nombre(), "El nombre", 160);
        validarLongitud(request.descripcion(), "La descripción", 1000);
        BigDecimal precio = request.precio();
        if (precio == null || precio.compareTo(BigDecimal.ZERO) < 0 || precio.scale() > 2
                || precio.precision() > 10) {
            throw new ValidationException("El precio debe ser un valor positivo con un máximo de dos decimales");
        }
        if (request.stock() == null || request.stock() < 0) {
            throw new ValidationException("El stock es obligatorio y no puede ser negativo");
        }
        if (request.categoriaId() == null || request.categoriaId() <= 0) {
            throw new ValidationException("Debe indicar una categoría válida");
        }
        if (!categoriaDao.existe(request.categoriaId())) {
            throw new ValidationException("La categoría indicada no existe");
        }
        List<Long> proveedorIds = request.proveedorIds() == null ? List.of() : request.proveedorIds();
        if (proveedorIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(proveedorIds).size() != proveedorIds.size()) {
            throw new ValidationException("Los proveedores deben tener identificadores válidos y no repetidos");
        }
        for (Long proveedorId : proveedorIds) {
            if (!proveedorDao.existe(proveedorId)) {
                throw new ValidationException("No existe el proveedor con id " + proveedorId);
            }
        }
    }

    private Producto convertir(long id, ProductoRequest request) {
        return new Producto(id, request.codigo().trim(), request.nombre().trim(), normalizar(request.descripcion()),
                request.precio(), request.stock(), request.categoriaId(),
                request.proveedorIds() == null ? List.of() : request.proveedorIds(), LocalDateTime.now());
    }

    private static ProductoResponse respuesta(Producto producto) {
        return new ProductoResponse(producto.id(), producto.codigo(), producto.nombre(), producto.descripcion(),
                producto.precio(), producto.stock(), producto.categoriaId(), producto.proveedorIds(),
                producto.fechaCreacion());
    }

    private static void validarTexto(String value, String campo, int maxLength) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new ValidationException(campo + " es obligatorio y no puede superar " + maxLength + " caracteres");
        }
    }

    private static void validarLongitud(String value, String campo, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw new ValidationException(campo + " no puede superar " + maxLength + " caracteres");
        }
    }

    private static String normalizar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}