package com.techstore.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.techstore.config.DatabaseConfig;
import com.techstore.config.JsonConfig;
import com.techstore.dao.jdbc.JdbcUsuarioDao;
import com.techstore.dto.LoginRequest;
import com.techstore.dto.RegistroRequest;
import com.techstore.dto.SesionResponse;
import com.techstore.dto.UsuarioResponse;
import com.techstore.exception.AuthenticationException;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.DuplicateUserException;
import com.techstore.exception.RateLimitException;
import com.techstore.exception.ValidationException;
import com.techstore.model.Usuario;
import com.techstore.model.UsuarioSesion;
import com.techstore.service.AuthService;
import com.techstore.service.BCryptPasswordHasher;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/api/auth/*")
public class AuthServlet extends HttpServlet {
    public static final String CSRF_SESSION_ATTRIBUTE = AuthServlet.class.getName() + ".csrfToken";
    public static final String CSRF_HEADER = "X-CSRF-Token";
    private static final Logger LOGGER = Logger.getLogger(AuthServlet.class.getName());
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final AuthService authService;

    public AuthServlet() {
        this(new AuthService(new JdbcUsuarioDao(DatabaseConfig.getDataSource()), new BCryptPasswordHasher()));
    }

    AuthServlet(AuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        String path = request.getPathInfo();
        if ("/csrf".equals(path)) {
            HttpSession session = request.getSession(true);
            escribirJson(response, HttpServletResponse.SC_OK, Map.of("csrfToken", obtenerToken(session)));
        } else if ("/session".equals(path)) {
            UsuarioSesion usuario = (UsuarioSesion) request.getAttribute(UsuarioSesion.SESSION_ATTRIBUTE);
            HttpSession session = request.getSession(false);
            escribirJson(response, HttpServletResponse.SC_OK,
                    new SesionResponse(new UsuarioResponse(usuario.idUsuario(), usuario.nombre(), usuario.apellidos(),
                            usuario.username(), usuario.email(), usuario.rol()), obtenerToken(session)));
        } else {
            escribirError(response, HttpServletResponse.SC_NOT_FOUND, "Ruta de autenticación inexistente");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setHeader("Cache-Control", "no-store");
        String path = request.getPathInfo();
        try {
            switch (path == null ? "" : path) {
                case "/register" -> registrar(request, response);
                case "/login" -> iniciarSesion(request, response);
                case "/logout" -> cerrarSesion(request, response);
                default -> escribirError(response, HttpServletResponse.SC_NOT_FOUND,
                        "Ruta de autenticación inexistente");
            }
        } catch (ValidationException | JsonProcessingException exception) {
            escribirError(response, HttpServletResponse.SC_BAD_REQUEST,
                    exception instanceof JsonProcessingException ? "El cuerpo JSON no es válido" : exception.getMessage());
        } catch (DuplicateUserException exception) {
            escribirError(response, HttpServletResponse.SC_CONFLICT, exception.getMessage());
        } catch (AuthenticationException exception) {
            escribirError(response, HttpServletResponse.SC_UNAUTHORIZED, exception.getMessage());
        } catch (RateLimitException exception) {
            escribirError(response, 429, exception.getMessage());
        } catch (DataAccessException exception) {
            if (exception.esViolacionIntegridad()) {
                escribirError(response, HttpServletResponse.SC_CONFLICT,
                        "El correo electrónico o el nombre de usuario ya están registrados");
            } else {
                LOGGER.log(Level.SEVERE, "Error interno durante la autenticación", exception);
                escribirError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Se ha producido un error interno en el servidor");
            }
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Error interno durante la autenticación", exception);
            escribirError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Se ha producido un error interno en el servidor");
        }
    }

    private void registrar(HttpServletRequest request, HttpServletResponse response) throws IOException {
        RegistroRequest body = JsonConfig.MAPPER.readValue(request.getInputStream(), RegistroRequest.class);
        Usuario nuevo = authService.registrar(body);
        escribirJson(response, HttpServletResponse.SC_CREATED, UsuarioResponse.desde(nuevo));
    }

    private void iniciarSesion(HttpServletRequest request, HttpServletResponse response) throws IOException {
        LoginRequest body = JsonConfig.MAPPER.readValue(request.getInputStream(), LoginRequest.class);
        Usuario usuario = authService.autenticar(body.email(), body.password(), request.getRemoteAddr());
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.removeAttribute(CSRF_SESSION_ATTRIBUTE);
        session.setMaxInactiveInterval(30 * 60);
        session.setAttribute(UsuarioSesion.SESSION_ATTRIBUTE, UsuarioSesion.desde(usuario));
        escribirJson(response, HttpServletResponse.SC_OK,
                new SesionResponse(UsuarioResponse.desde(usuario), obtenerToken(session)));
    }

    private void cerrarSesion(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private String obtenerToken(HttpSession session) {
        Object existing = session.getAttribute(CSRF_SESSION_ATTRIBUTE);
        if (existing instanceof String token) {
            return token;
        }
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(CSRF_SESSION_ATTRIBUTE, token);
        return token;
    }

    private void escribirJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setStatus(status);
        JsonConfig.MAPPER.writeValue(response.getWriter(), body);
    }

    private void escribirError(HttpServletResponse response, int status, String message) throws IOException {
        escribirJson(response, status, Map.of("error", message == null ? "Solicitud no válida" : message));
    }
}