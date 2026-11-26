package com.techstore.controller;

import com.techstore.config.DatabaseConfig;
import com.techstore.dao.jdbc.JdbcProveedorDao;
import com.techstore.dto.ProveedorRequest;
import com.techstore.dto.ProveedorResponse;
import com.techstore.service.CrudService;
import com.techstore.service.ProveedorService;
import jakarta.servlet.annotation.WebServlet;

@WebServlet("/api/proveedores/*")
public class ProveedorServlet extends AbstractCrudServlet<ProveedorRequest, ProveedorResponse> {
    private final ProveedorService service = new ProveedorService(new JdbcProveedorDao(DatabaseConfig.getDataSource()));

    @Override
    protected CrudService<ProveedorRequest, ProveedorResponse> service() {
        return service;
    }

    @Override
    protected Class<ProveedorRequest> requestType() {
        return ProveedorRequest.class;
    }
}