package com.techstore.controller;

import com.techstore.dto.RegistroRequest;
import com.techstore.exception.AuthenticationException;
import com.techstore.exception.DuplicateUserException;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;
import com.techstore.model.UsuarioSesion;
import com.techstore.service.AuthService;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServletTest {
    @Test
    void inicioCorrectoRotaIdDeSesionYNoDevuelveElHash() throws Exception {
        AuthService service = mock(AuthService.class);
        AuthServlet servlet = new AuthServlet(service);
        Usuario admin = usuario(RolUsuario.ADMIN);
        when(service.autenticar("admin@example.invalid", "ClaveSegura#2026", "127.0.0.1")).thenReturn(admin);
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute(AuthServlet.CSRF_SESSION_ATTRIBUTE)).thenReturn(null);
        HttpServletRequest request = request("/login", """
                {"email":"admin@example.invalid","password":"ClaveSegura#2026"}
                """);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(request.getSession(true)).thenReturn(session);
        StringWriter body = new StringWriter();
        HttpServletResponse response = response(body);

        servlet.doPost(request, response);

        verify(request).changeSessionId();
        verify(session).removeAttribute(AuthServlet.CSRF_SESSION_ATTRIBUTE);
        verify(session).setAttribute(org.mockito.ArgumentMatchers.eq(UsuarioSesion.SESSION_ATTRIBUTE),
                any(UsuarioSesion.class));
        verify(response).setStatus(HttpServletResponse.SC_OK);
        assertTrue(body.toString().contains("ADMIN"));
        assertFalse(body.toString().contains("passwordHash"));
        assertFalse(body.toString().contains("password_hash"));
    }

    @Test
    void registroCorrectoDevuelve201YDuplicados409() throws Exception {
        AuthService service = mock(AuthService.class);
        AuthServlet servlet = new AuthServlet(service);
        Usuario user = usuario(RolUsuario.USUARIO);
        when(service.registrar(any(RegistroRequest.class))).thenReturn(user);
        StringWriter createdBody = new StringWriter();
        HttpServletResponse createdResponse = response(createdBody);

        servlet.doPost(request("/register", """
                {"nombre":"Ana","apellidos":"Pérez","username":"ana","email":"ana@example.invalid",
                "password":"ClaveSegura#2026","confirmacionPassword":"ClaveSegura#2026"}
                """), createdResponse);

        verify(createdResponse).setStatus(HttpServletResponse.SC_CREATED);
        assertTrue(createdBody.toString().contains("USUARIO"));

        when(service.registrar(any(RegistroRequest.class))).thenThrow(new DuplicateUserException());
        HttpServletResponse duplicateResponse = response(new StringWriter());
        servlet.doPost(request("/register", """
                {"nombre":"Ana","apellidos":"Pérez","username":"ana","email":"ana@example.invalid",
                "password":"ClaveSegura#2026","confirmacionPassword":"ClaveSegura#2026"}
                """), duplicateResponse);
        verify(duplicateResponse).setStatus(HttpServletResponse.SC_CONFLICT);
    }

    @Test
    void credencialesIncorrectasDevuelven401YCierreInvalidaLaSesion() throws Exception {
        AuthService service = mock(AuthService.class);
        AuthServlet servlet = new AuthServlet(service);
        when(service.autenticar("ana@example.invalid", "incorrecta", "127.0.0.1"))
                .thenThrow(new AuthenticationException());
        HttpServletResponse failureResponse = response(new StringWriter());
        HttpServletRequest failureRequest = request("/login", """
                {"email":"ana@example.invalid","password":"incorrecta"}
                """);
        when(failureRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        servlet.doPost(failureRequest, failureResponse);

        verify(failureResponse).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        HttpSession session = mock(HttpSession.class);
        HttpServletRequest logoutRequest = mock(HttpServletRequest.class);
        when(logoutRequest.getPathInfo()).thenReturn("/logout");
        when(logoutRequest.getSession(false)).thenReturn(session);
        HttpServletResponse logoutResponse = response(new StringWriter());
        servlet.doPost(logoutRequest, logoutResponse);

        verify(session).invalidate();
        verify(logoutResponse).setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private HttpServletRequest request(String path, String body) throws IOException {
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ByteArrayInputStream input = new ByteArrayInputStream(bytes);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getPathInfo()).thenReturn(path);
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
        return request;
    }

    private HttpServletResponse response(StringWriter body) throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        return response;
    }

    private Usuario usuario(RolUsuario rol) {
        return new Usuario(1, "Ana", "Pérez", "ana", "ana@example.invalid", "$2a$12$hash-de-prueba",
                rol, LocalDateTime.now());
    }
}