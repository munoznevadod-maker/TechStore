package com.techstore.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.techstore.config.JsonConfig;
import com.techstore.dto.ApiMessage;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.service.CrudService;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class AbstractCrudServlet<Q, R> extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(AbstractCrudServlet.class.getName());

    protected abstract CrudService<Q, R> service();

    protected abstract Class<Q> requestType();

    protected List<R> listar(HttpServletRequest request) {
        return service().listar();
    }

    @Override
    protected final void doGet(HttpServletRequest request, HttpServletResponse response) {
        ejecutar(response, () -> {
            Long id = leerIdOpcional(request);
            escribirJson(response, HttpServletResponse.SC_OK,
                    id == null ? listar(request) : service().obtener(id));
        });
    }

    @Override
    protected final void doPost(HttpServletRequest request, HttpServletResponse response) {
        ejecutar(response, () -> {
            if (request.getPathInfo() != null && !request.getPathInfo().equals("/")) {
                throw new ValidationException("La creación debe solicitarse en la ruta de colección");
            }
            Q body = JsonConfig.MAPPER.readValue(request.getInputStream(), requestType());
            escribirJson(response, HttpServletResponse.SC_CREATED, service().crear(body));
        });
    }

    @Override
    protected final void doPut(HttpServletRequest request, HttpServletResponse response) {
        ejecutar(response, () -> {
            long id = leerIdObligatorio(request);
            Q body = JsonConfig.MAPPER.readValue(request.getInputStream(), requestType());
            escribirJson(response, HttpServletResponse.SC_OK, service().actualizar(id, body));
        });
    }

    @Override
    protected final void doDelete(HttpServletRequest request, HttpServletResponse response) {
        ejecutar(response, () -> {
            long id = leerIdObligatorio(request);
            service().eliminar(id);
            escribirJson(response, HttpServletResponse.SC_OK, new ApiMessage("Registro eliminado correctamente"));
        });
    }

    private Long leerIdOpcional(HttpServletRequest request) {
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || pathInfo.isBlank() || pathInfo.equals("/")) {
            return null;
        }
        return parsearId(pathInfo);
    }

    private long leerIdObligatorio(HttpServletRequest request) {
        Long id = leerIdOpcional(request);
        if (id == null) {
            throw new ValidationException("Debe indicar un identificador en la ruta");
        }
        return id;
    }

    private long parsearId(String pathInfo) {
        String value = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        try {
            long id = Long.parseLong(value);
            if (id <= 0) {
                throw new NumberFormatException("El identificador debe ser positivo");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ValidationException("El identificador de la ruta no es válido");
        }
    }

    private void ejecutar(HttpServletResponse response, Accion accion) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        try {
            accion.ejecutar();
        } catch (ValidationException | IllegalArgumentException exception) {
            escribirError(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
        } catch (NotFoundException exception) {
            escribirError(response, HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        } catch (JsonProcessingException exception) {
            escribirError(response, HttpServletResponse.SC_BAD_REQUEST, "El cuerpo JSON no es válido");
        } catch (DataAccessException exception) {
            if (exception.esViolacionIntegridad()) {
                escribirError(response, HttpServletResponse.SC_CONFLICT,
                        "La operación entra en conflicto con los datos o su integridad referencial");
            } else {
                LOGGER.log(Level.SEVERE, "Error interno al procesar una solicitud REST", exception);
                escribirError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Se ha producido un error interno en el servidor");
            }
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Error interno al procesar una solicitud REST", exception);
            escribirError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Se ha producido un error interno en el servidor");
        }
    }

    private void escribirJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        JsonConfig.MAPPER.writeValue(response.getWriter(), body);
    }

    private void escribirError(HttpServletResponse response, int status, String message) {
        try {
            escribirJson(response, status, Map.of("error", message == null ? "Solicitud no válida" : message));
        } catch (IOException exception) {
            LOGGER.log(Level.WARNING, "No se pudo escribir la respuesta JSON de error", exception);
        }
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws Exception;
    }
}