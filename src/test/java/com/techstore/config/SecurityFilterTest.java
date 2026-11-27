package com.techstore.config;

import com.techstore.controller.AuthServlet;
import com.techstore.model.RolUsuario;
import com.techstore.model.UsuarioSesion;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityFilterTest {
    private final SecurityFilter filter = new SecurityFilter();

    @Test
    void bloqueaApiSinAutenticarConHttp401() throws Exception {
        HttpServletRequest request = request("/api/productos", "GET", null, null);
        HttpServletResponse response = response();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void redirigeAlLoginCuandoSeSolicitaElPanelSinSesion() throws Exception {
        HttpServletRequest request = request("/index.html", "GET", null, null);
        HttpServletResponse response = response();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).sendRedirect("/login.html");
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void usuarioPuedeConsultarProductosPeroNoModificarNiVerProveedores() throws Exception {
        UsuarioSesion usuario = usuario(RolUsuario.USUARIO);
        HttpSession session = session(usuario, "token");
        HttpServletResponse response = response();
        FilterChain chain = mock(FilterChain.class);

        HttpServletRequest getProducts = request("/api/productos", "GET", session, null);
        filter.doFilter(getProducts, response, chain);
        verify(chain).doFilter(getProducts, response);

        HttpServletRequest updateProduct = request("/api/productos/1", "PUT", session, "token");
        filter.doFilter(updateProduct, response, chain);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);

        HttpServletRequest suppliers = request("/api/proveedores", "GET", session, null);
        filter.doFilter(suppliers, response, chain);
        verify(response, org.mockito.Mockito.times(2)).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    void adminNecesitaTokenCsrfParaEscriturasYConTokenPuedeContinuar() throws Exception {
        HttpSession session = session(usuario(RolUsuario.ADMIN), "secreto-csrf-de-prueba");
        HttpServletResponse response = response();
        FilterChain chain = mock(FilterChain.class);

        HttpServletRequest withoutToken = request("/api/productos", "POST", session, null);
        filter.doFilter(withoutToken, response, chain);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(withoutToken, response);

        HttpServletRequest withToken = request("/api/productos", "POST", session, "secreto-csrf-de-prueba");
        filter.doFilter(withToken, response, chain);
        verify(chain).doFilter(withToken, response);
    }

    @Test
    void registroPublicoTambienExigeTokenCsrf() throws Exception {
        HttpServletRequest request = request("/api/auth/register", "POST", null, null);
        HttpServletResponse response = response();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    void emiteErrorJsonLegibleParaSolicitudNoAutenticada() throws Exception {
        StringWriter body = new StringWriter();
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        HttpServletRequest request = request("/api/productos", "GET", null, null);

        filter.doFilter(request, response, mock(FilterChain.class));

        assertTrue(body.toString().contains("iniciar sesión"));
        verify(response).setContentType("application/json");
    }

    private HttpServletRequest request(String path, String method, HttpSession session, String csrf) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(path);
        when(request.getContextPath()).thenReturn("");
        when(request.getMethod()).thenReturn(method);
        when(request.getSession(false)).thenReturn(session);
        when(request.getContextPath()).thenReturn("");
        if (csrf != null) when(request.getHeader(AuthServlet.CSRF_HEADER)).thenReturn(csrf);
        return request;
    }

    private HttpSession session(UsuarioSesion usuario, String csrf) {
        HttpSession session = mock(HttpSession.class);
        when(session.getAttribute(UsuarioSesion.SESSION_ATTRIBUTE)).thenReturn(usuario);
        when(session.getAttribute(AuthServlet.CSRF_SESSION_ATTRIBUTE)).thenReturn(csrf);
        return session;
    }

    private UsuarioSesion usuario(RolUsuario rol) {
        return new UsuarioSesion(1, "Ana", "Pérez", "ana", "ana@example.invalid", rol);
    }

    private HttpServletResponse response() throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        return response;
    }
}