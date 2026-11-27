package com.techstore.service;

import com.techstore.dao.UsuarioDao;
import com.techstore.dto.RegistroRequest;
import com.techstore.exception.AuthenticationException;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.DuplicateUserException;
import com.techstore.exception.RateLimitException;
import com.techstore.exception.ValidationException;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.regex.Pattern;

public class AuthService {
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9._-]{3,30}");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final PasswordHasher DUMMY_PASSWORD_HASHER = new BCryptPasswordHasher();
    private static final String DUMMY_PASSWORD_HASH = DUMMY_PASSWORD_HASHER.hash("random-unusable-password");
    private final UsuarioDao usuarioDao;
    private final PasswordHasher passwordHasher;
    private final LoginAttemptLimiter loginAttemptLimiter;

    public AuthService(UsuarioDao usuarioDao, PasswordHasher passwordHasher) {
        this(usuarioDao, passwordHasher, new LoginAttemptLimiter());
    }

    public AuthService(UsuarioDao usuarioDao, PasswordHasher passwordHasher, LoginAttemptLimiter loginAttemptLimiter) {
        this.usuarioDao = usuarioDao;
        this.passwordHasher = passwordHasher;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    public Usuario registrar(RegistroRequest request) {
        if (request == null) {
            throw new ValidationException("Debes completar todos los campos");
        }
        String nombre = limpiar(request.nombre());
        String apellidos = limpiar(request.apellidos());
        String username = normalizarUsername(request.username());
        String email = normalizarEmail(request.email());
        validarTexto(nombre, 80, "El nombre es obligatorio y no puede superar 80 caracteres");
        validarTexto(apellidos, 120, "Los apellidos son obligatorios y no pueden superar 120 caracteres");
        if (!USERNAME.matcher(username).matches()) {
            throw new ValidationException("El nombre de usuario debe tener entre 3 y 30 caracteres alfanuméricos, puntos, guiones o guiones bajos");
        }
        if (email.length() > 160 || !EMAIL.matcher(email).matches()) {
            throw new ValidationException("Introduce un correo electrónico válido");
        }
        validarPassword(request.password());
        if (!request.password().equals(request.confirmacionPassword())) {
            throw new ValidationException("Las contraseñas no coinciden");
        }
        if (usuarioDao.existePorEmailOUsername(email, username)) {
            throw new DuplicateUserException();
        }

        Usuario nuevo = new Usuario(0, nombre, apellidos, username, email, passwordHasher.hash(request.password()),
                RolUsuario.USUARIO, LocalDateTime.now());
        try {
            return usuarioDao.insertar(nuevo);
        } catch (DataAccessException exception) {
            if (exception.esViolacionIntegridad()) {
                throw new DuplicateUserException();
            }
            throw exception;
        }
    }

    public Usuario autenticar(String email, String password, String clientAddress) {
        String normalizedEmail = normalizarEmail(email);
        String key = (clientAddress == null ? "desconocido" : clientAddress) + "|" + normalizedEmail;
        if (loginAttemptLimiter.bloqueado(key)) {
            throw new RateLimitException();
        }
        Usuario usuario = usuarioDao.buscarPorEmail(normalizedEmail).orElse(null);
        String attemptedPassword = password == null ? "" : password;
        boolean validPassword = usuario == null
                ? passwordHasher.coincide(attemptedPassword, DUMMY_PASSWORD_HASH)
                : passwordHasher.coincide(attemptedPassword, usuario.passwordHash());
        if (usuario == null || !validPassword) {
            loginAttemptLimiter.registrarFallo(key);
            throw new AuthenticationException();
        }
        loginAttemptLimiter.limpiar(key);
        return usuario;
    }

    private void validarPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ValidationException("La contraseña debe tener al menos 12 caracteres y como máximo 72 bytes UTF-8");
        }
    }

    private void validarTexto(String value, int maxLength, String message) {
        if (value.isBlank() || value.length() > maxLength) {
            throw new ValidationException(message);
        }
    }

    private String limpiar(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizarEmail(String value) {
        return limpiar(value).toLowerCase(Locale.ROOT);
    }

    private String normalizarUsername(String value) {
        return limpiar(value).toLowerCase(Locale.ROOT);
    }
}