package com.techstore.controller;

import com.techstore.dto.CategoriaRequest;
import com.techstore.dto.CategoriaResponse;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.NotFoundException;
import com.techstore.exception.ValidationException;
import com.techstore.service.CrudService;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AbstractCrudServletTest {
    @Test
    void listarDevuelveHttp200() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.listar()).thenReturn(List.of(new CategoriaResponse(1, "Componentes", null)));
        TestServlet servlet = new TestServlet(service);
        HttpServletResponse response = response(new StringWriter());

        servlet.doGet(mock(HttpServletRequest.class), response);

        assertStatus(response, HttpServletResponse.SC_OK);
    }

    @Test
    void crearDevuelveHttp201() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.crear(any(CategoriaRequest.class))).thenReturn(new CategoriaResponse(1, "Nueva", null));
        TestServlet servlet = new TestServlet(service);
        HttpServletRequest request = request(null, "{\"nombre\":\"Nueva\"}");
        HttpServletResponse response = response(new StringWriter());

        servlet.doPost(request, response);

        assertStatus(response, HttpServletResponse.SC_CREATED);
    }

    @Test
    void jsonMalformadoYErrorDeValidacionDevuelvenHttp400() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.crear(any(CategoriaRequest.class))).thenThrow(new ValidationException("Nombre requerido"));
        TestServlet servlet = new TestServlet(service);
        HttpServletResponse malformedResponse = response(new StringWriter());

        servlet.doPost(request(null, "{"), malformedResponse);

        assertStatus(malformedResponse, HttpServletResponse.SC_BAD_REQUEST);
        HttpServletResponse validationResponse = response(new StringWriter());

        servlet.doPost(request(null, "{\"nombre\":\" \"}"), validationResponse);

        assertStatus(validationResponse, HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    void registroInexistenteDevuelveHttp404() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.obtener(404)).thenThrow(new NotFoundException("No existe"));
        TestServlet servlet = new TestServlet(service);
        HttpServletResponse response = response(new StringWriter());

        servlet.doGet(request("/404", null), response);

        assertStatus(response, HttpServletResponse.SC_NOT_FOUND);
    }

    @Test
    void identificadorInvalidoDevuelveHttp400() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        TestServlet servlet = new TestServlet(service);
        HttpServletResponse response = response(new StringWriter());

        servlet.doGet(request("/no-es-id", null), response);

        assertStatus(response, HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    void errorDeIntegridadSeDevuelveComoConflictoSinDetallesSql() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.listar()).thenThrow(new DataAccessException("No se pudo consultar",
                new SQLException("Duplicate entry secret-value", "23000", 1062)));
        TestServlet servlet = new TestServlet(service);
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter responseBody = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseBody));

        servlet.doGet(request, response);

        ArgumentCaptor<Integer> status = ArgumentCaptor.forClass(Integer.class);
        verify(response).setStatus(status.capture());
        assertEquals(HttpServletResponse.SC_CONFLICT, status.getValue());
        assertFalse(responseBody.toString().contains("secret-value"));
    }

    @Test
    void errorDeBaseDeDatosNoRelacionadoConIntegridadDevuelveHttp500() throws Exception {
        @SuppressWarnings("unchecked")
        CrudService<CategoriaRequest, CategoriaResponse> service = mock(CrudService.class);
        when(service.listar()).thenThrow(new DataAccessException("Error interno",
                new SQLException("private database details", "08006")));
        TestServlet servlet = new TestServlet(service);
        StringWriter responseBody = new StringWriter();
        HttpServletResponse response = response(responseBody);

        servlet.doGet(mock(HttpServletRequest.class), response);

        assertStatus(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        assertFalse(responseBody.toString().contains("private database details"));
    }

    private HttpServletResponse response(StringWriter body) throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        return response;
    }

    private HttpServletRequest request(String pathInfo, String body) throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getPathInfo()).thenReturn(pathInfo);
        if (body != null) {
            byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            when(request.getInputStream()).thenReturn(new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return input.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                }

                @Override
                public int read() {
                    return input.read();
                }
            });
        }
        return request;
    }

    private void assertStatus(HttpServletResponse response, int expectedStatus) throws Exception {
        ArgumentCaptor<Integer> status = ArgumentCaptor.forClass(Integer.class);
        verify(response).setStatus(status.capture());
        assertEquals(expectedStatus, status.getValue());
    }

    private static final class TestServlet extends AbstractCrudServlet<CategoriaRequest, CategoriaResponse> {
        private final CrudService<CategoriaRequest, CategoriaResponse> service;

        private TestServlet(CrudService<CategoriaRequest, CategoriaResponse> service) {
            this.service = service;
        }

        @Override
        protected CrudService<CategoriaRequest, CategoriaResponse> service() {
            return service;
        }

        @Override
        protected Class<CategoriaRequest> requestType() {
            return CategoriaRequest.class;
        }
    }
}