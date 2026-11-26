package com.techstore.controller;

import com.techstore.config.DatabaseConfig;
import com.techstore.dao.jdbc.JdbcCategoriaDao;
import com.techstore.dao.jdbc.JdbcProductoDao;
import com.techstore.dao.jdbc.JdbcProveedorDao;
import com.techstore.dto.ProductoRequest;
import com.techstore.dto.ProductoResponse;
import com.techstore.service.CrudService;
import com.techstore.service.ProductoService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;

import java.math.BigDecimal;
import java.util.List;

@WebServlet("/api/productos/*")
public class ProductoServlet extends AbstractCrudServlet<ProductoRequest, ProductoResponse> {
    private final ProductoService service = new ProductoService(
            new JdbcProductoDao(DatabaseConfig.getDataSource()),
            new JdbcCategoriaDao(DatabaseConfig.getDataSource()),
            new JdbcProveedorDao(DatabaseConfig.getDataSource()));

    @Override
    protected CrudService<ProductoRequest, ProductoResponse> service() {
        return service;
    }

    @Override
    protected Class<ProductoRequest> requestType() {
        return ProductoRequest.class;
    }

    @Override
    protected List<ProductoResponse> listar(HttpServletRequest request) {
        return service.filtrar(parametroTexto(request, "q"), parametroLong(request, "categoriaId"),
                parametroDecimal(request, "precioMin"), parametroDecimal(request, "precioMax"),
                parametroEntero(request, "stockMin"));
    }

    private String parametroTexto(HttpServletRequest request, String nombre) {
        String value = request.getParameter(nombre);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Long parametroLong(HttpServletRequest request, String nombre) {
        String value = parametroTexto(request, nombre);
        return value == null ? null : Long.parseLong(value);
    }

    private Integer parametroEntero(HttpServletRequest request, String nombre) {
        String value = parametroTexto(request, nombre);
        return value == null ? null : Integer.parseInt(value);
    }

    private BigDecimal parametroDecimal(HttpServletRequest request, String nombre) {
        String value = parametroTexto(request, nombre);
        return value == null ? null : new BigDecimal(value);
    }
}