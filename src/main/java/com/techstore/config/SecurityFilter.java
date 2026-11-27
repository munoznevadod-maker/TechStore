package com.techstore.config;

import com.techstore.controller.AuthServlet;
import com.techstore.model.RolUsuario;
import com.techstore.model.UsuarioSesion;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.Map;

@WebFilter("/*")
public class SecurityFilter implements Filter {
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "same-origin");
        response.setHeader("X-Frame-Options", "DENY");

        String path = path(request);
        if (esRecursoEstaticoPublico(path) || path.equals("/api/auth/csrf")) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);
        UsuarioSesion usuario = session == null ? null
                : (UsuarioSesion) session.getAttribute(UsuarioSesion.SESSION_ATTRIBUTE);
        boolean endpointPublicoAuth = path.equals("/api/auth/login") || path.equals("/api/auth/register");
        if (usuario == null && !endpointPublicoAuth) {
            if (path.startsWith("/api/")) {
                escribirError(response, HttpServletResponse.SC_UNAUTHORIZED, "Debes iniciar sesión para continuar");
            } else {
                response.sendRedirect(request.getContextPath() + "/login.html");
            }
            return;
        }
        if (usuario != null) {
            request.setAttribute(UsuarioSesion.SESSION_ATTRIBUTE, usuario);
        }

        if (usuario != null && path.startsWith("/api/") && !path.startsWith("/api/auth/")
                && !puedeAcceder(usuario.rol(), path, request.getMethod())) {
            escribirError(response, HttpServletResponse.SC_FORBIDDEN, "No tienes permisos para realizar esta operación");
            return;
        }
        if (path.startsWith("/api/") && !esMetodoSeguro(request.getMethod()) && !csrfValido(request, session)) {
            escribirError(response, HttpServletResponse.SC_FORBIDDEN, "La solicitud no superó la validación CSRF");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean puedeAcceder(RolUsuario rol, String path, String method) {
        if (rol == RolUsuario.ADMIN) {
            return true;
        }
        return "GET".equals(method) && (path.equals("/api/productos") || path.startsWith("/api/productos/")
                || path.equals("/api/categorias")
                || path.startsWith("/api/categorias/"));
    }

    private boolean csrfValido(HttpServletRequest request, HttpSession session) {
        if (session == null) {
            return false;
        }
        Object expected = session.getAttribute(AuthServlet.CSRF_SESSION_ATTRIBUTE);
        String supplied = request.getHeader(AuthServlet.CSRF_HEADER);
        return expected instanceof String token && supplied != null
                && MessageDigest.isEqual(token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                supplied.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private boolean esMetodoSeguro(String method) {
        return "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
    }

    private boolean esRecursoEstaticoPublico(String path) {
        return path.equals("/login.html") || path.equals("/register.html") || path.startsWith("/css/")
                || path.equals("/js/auth.js") || path.startsWith("/assets/") || path.equals("/favicon.ico");
    }

    private String path(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = requestUri.substring(contextPath == null ? 0 : contextPath.length());
        return path.isEmpty() ? "/" : path;
    }

    private void escribirError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        JsonConfig.MAPPER.writeValue(response.getWriter(), Map.of("error", message));
    }
}