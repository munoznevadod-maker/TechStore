package com.techstore.controller;

import com.techstore.config.DatabaseConfig;
import com.techstore.dao.jdbc.JdbcCategoriaDao;
import com.techstore.dto.CategoriaRequest;
import com.techstore.dto.CategoriaResponse;
import com.techstore.service.CategoriaService;
import com.techstore.service.CrudService;
import jakarta.servlet.annotation.WebServlet;

@WebServlet("/api/categorias/*")
public class CategoriaServlet extends AbstractCrudServlet<CategoriaRequest, CategoriaResponse> {
    private final CategoriaService service = new CategoriaService(new JdbcCategoriaDao(DatabaseConfig.getDataSource()));

    @Override
    protected CrudService<CategoriaRequest, CategoriaResponse> service() {
        return service;
    }

    @Override
    protected Class<CategoriaRequest> requestType() {
        return CategoriaRequest.class;
    }
}