package com.techstore.service;

import com.techstore.dao.ProveedorDao;
import com.techstore.dto.ProveedorRequest;
import com.techstore.dto.ProveedorResponse;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Proveedor;

import java.util.List;

public class ProveedorService implements CrudService<ProveedorRequest, ProveedorResponse> {
    private final ProveedorDao proveedorDao;

    public ProveedorService(ProveedorDao proveedorDao) {
        this.proveedorDao = proveedorDao;
    }

    @Override
    public List<ProveedorResponse> listar() {
        return proveedorDao.listar().stream().map(ProveedorService::respuesta).toList();
    }

    @Override
    public ProveedorResponse obtener(long id) {
        return proveedorDao.buscarPorId(id).map(ProveedorService::respuesta)
                .orElseThrow(() -> new NotFoundException("No existe el proveedor con id " + id));
    }

    @Override
    public ProveedorResponse crear(ProveedorRequest request) {
        validar(request);
        return respuesta(proveedorDao.insertar(convertir(request)));
    }

    @Override
    public ProveedorResponse actualizar(long id, ProveedorRequest request) {
        validar(request);
        if (!proveedorDao.actualizar(id, convertir(request))) {
            throw new NotFoundException("No existe el proveedor con id " + id);
        }
        return obtener(id);
    }

    @Override
    public void eliminar(long id) {
        if (!proveedorDao.eliminar(id)) {
            throw new NotFoundException("No existe el proveedor con id " + id);
        }
    }

    private void validar(ProveedorRequest request) {
        if (request == null || request.nombre() == null || request.nombre().isBlank()) {
            throw new ValidationException("El nombre del proveedor es obligatorio");
        }
        if (request.nombre().trim().length() > 120 || superaLongitud(request.contacto(), 120)
                || superaLongitud(request.email(), 160) || superaLongitud(request.telefono(), 30)
                || superaLongitud(request.direccion(), 250)) {
            throw new ValidationException("Uno o más campos del proveedor superan su longitud máxima");
        }
        if (request.email() != null && !request.email().isBlank()
                && !request.email().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ValidationException("El correo electrónico del proveedor no es válido");
        }
    }

    private Proveedor convertir(ProveedorRequest request) {
        return new Proveedor(0, request.nombre().trim(), normalizar(request.contacto()),
                normalizar(request.email()), normalizar(request.telefono()), normalizar(request.direccion()));
    }

    private static boolean superaLongitud(String value, int maxLength) {
        return value != null && value.length() > maxLength;
    }

    private static String normalizar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ProveedorResponse respuesta(Proveedor proveedor) {
        return new ProveedorResponse(proveedor.id(), proveedor.nombre(), proveedor.contacto(), proveedor.email(),
                proveedor.telefono(), proveedor.direccion());
    }
}